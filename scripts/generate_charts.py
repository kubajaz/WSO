import csv
import os
from statistics import mean


RESULTS_DIR = "results"
OUT_DIR = os.path.join(RESULTS_DIR, "charts")


def read_csv(path):
    rows = []
    with open(path, "r", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for row in reader:
            rows.append(
                {
                    "algorithm": row["algorithm"],
                    "makespan_seconds": float(row["makespan_seconds"]),
                    "total_energy_kwh": float(row["total_energy_kwh"]),
                    "sla_violations": float(row["sla_violations"]),
                }
            )
    return rows


def group_by_algorithm(rows):
    grouped = {"RR": [], "EATA": []}
    for r in rows:
        if r["algorithm"].startswith("RR"):
            grouped["RR"].append(r)
        elif r["algorithm"].startswith("EATA"):
            grouped["EATA"].append(r)
    return grouped


def parse_meta(label):
    parts = label.split("|")
    meta = {"algorithm": parts[0]}
    for p in parts[1:]:
        if "=" in p:
            k, v = p.split("=", 1)
            meta[k] = v
    return meta


def metric_avg(rows, metric):
    return mean([r[metric] for r in rows]) if rows else 0.0


def save_text(path, content):
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)


def bar_chart_svg(title, labels, values, out_path, y_label, x_label_rotation=0, margin_bottom=90):
    width = 900
    height = 520
    margin_left = 90
    margin_right = 40
    margin_top = 70
    chart_w = width - margin_left - margin_right
    chart_h = height - margin_top - margin_bottom

    max_v = max(values) if values else 1.0
    max_v = max_v * 1.1 if max_v > 0 else 1.0

    bar_w = chart_w / max(1, len(values)) * 0.55
    gap = chart_w / max(1, len(values))

    svg = []
    svg.append(f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}">')
    svg.append('<rect width="100%" height="100%" fill="white"/>')
    svg.append(f'<text x="{width/2}" y="36" text-anchor="middle" font-family="Arial" font-size="22">{title}</text>')

    # axes
    x0 = margin_left
    y0 = margin_top + chart_h
    svg.append(f'<line x1="{x0}" y1="{margin_top}" x2="{x0}" y2="{y0}" stroke="black" />')
    svg.append(f'<line x1="{x0}" y1="{y0}" x2="{x0 + chart_w}" y2="{y0}" stroke="black" />')

    # y ticks
    for i in range(6):
        frac = i / 5.0
        y = y0 - frac * chart_h
        val = frac * max_v
        svg.append(f'<line x1="{x0-5}" y1="{y}" x2="{x0}" y2="{y}" stroke="black" />')
        svg.append(f'<text x="{x0-10}" y="{y+4}" text-anchor="end" font-family="Arial" font-size="12">{val:.2f}</text>')
        svg.append(f'<line x1="{x0}" y1="{y}" x2="{x0 + chart_w}" y2="{y}" stroke="#e6e6e6" />')

    # bars
    colors = ["#2E86AB", "#E07A5F", "#5C946E", "#9A6FB0", "#F2CC8F", "#8D99AE"]
    for i, v in enumerate(values):
        h = (v / max_v) * chart_h if max_v else 0
        x = x0 + i * gap + (gap - bar_w) / 2
        y = y0 - h
        color = colors[i % len(colors)]
        svg.append(f'<rect x="{x}" y="{y}" width="{bar_w}" height="{h}" fill="{color}" />')
        svg.append(f'<text x="{x + bar_w/2}" y="{y-8}" text-anchor="middle" font-family="Arial" font-size="12">{v:.3f}</text>')
        label_x = x + bar_w / 2
        label_y = y0 + 24
        if x_label_rotation == 0:
            svg.append(
                f'<text x="{label_x}" y="{label_y}" text-anchor="middle" '
                f'font-family="Arial" font-size="12">{labels[i]}</text>'
            )
        else:
            svg.append(
                f'<text x="{label_x}" y="{label_y}" text-anchor="end" '
                f'transform="rotate({x_label_rotation},{label_x},{label_y})" '
                f'font-family="Arial" font-size="12">{labels[i]}</text>'
            )

    svg.append(f'<text x="{16}" y="{margin_top + chart_h/2}" transform="rotate(-90,16,{margin_top + chart_h/2})" text-anchor="middle" font-family="Arial" font-size="13">{y_label}</text>')
    svg.append("</svg>")
    save_text(out_path, "\n".join(svg))


def paired_metric_chart(rows, metric, metric_title, y_label, out_path):
    grouped = group_by_algorithm(rows)
    rr = grouped["RR"]
    eata = grouped["EATA"]
    n = min(len(rr), len(eata))
    labels = [f"Run {i+1}" for i in range(n)]
    values = []
    labels_out = []
    for i in range(n):
        labels_out.append(f"RR {i+1}")
        values.append(rr[i][metric])
        labels_out.append(f"EATA {i+1}")
        values.append(eata[i][metric])
    bar_chart_svg(metric_title, labels_out, values, out_path, y_label)


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    files = sorted(
        [f for f in os.listdir(RESULTS_DIR) if f.startswith("experiment_results_") and f.endswith(".csv")]
    )
    if not files:
        raise SystemExit("No result CSV files found.")

    latest = files[-1]
    latest_path = os.path.join(RESULTS_DIR, latest)
    latest_rows = read_csv(latest_path)
    latest_meta_rows = []
    for row in latest_rows:
        meta = parse_meta(row["algorithm"])
        row_copy = dict(row)
        row_copy["meta"] = meta
        latest_meta_rows.append(row_copy)

    # Focus charts on baseline scenario for readability.
    focus_rows = [
        r for r in latest_meta_rows
        if (
            r["meta"].get("scale") == "base"
            and r["meta"].get("hosts") == "6"
            and r["meta"].get("vms") == "18"
            and (
                r["meta"].get("algorithm") == "RR"
                or (r["meta"].get("algorithm") == "EATA" and r["meta"].get("thr") == "0.80")
            )
        )
    ]
    latest_rows = focus_rows if focus_rows else latest_rows

    # Chart 1: makespan per run RR/EATA latest
    paired_metric_chart(
        latest_rows,
        "makespan_seconds",
        "Makespan na kolejnych runach (RR vs EATA)",
        "Czas [s]",
        os.path.join(OUT_DIR, "02_makespan_per_run_latest.svg"),
    )

    # Chart 2: energy per run RR/EATA latest
    paired_metric_chart(
        latest_rows,
        "total_energy_kwh",
        "Zuzycie energii na kolejnych runach (RR vs EATA)",
        "Energia [kWh]",
        os.path.join(OUT_DIR, "03_energy_per_run_latest.svg"),
    )

    # Chart 4: compare all result versions (mean values)
    version_labels = []
    makespan_values = []
    energy_values = []
    for name in files:
        rows = read_csv(os.path.join(RESULTS_DIR, name))
        rows_meta = []
        for row in rows:
            m = parse_meta(row["algorithm"])
            rcopy = dict(row)
            rcopy["meta"] = m
            rows_meta.append(rcopy)

        # For matrix files, use focused subset; for legacy files, keep all.
        if any("scale" in r["meta"] for r in rows_meta):
            rows_focused = [
                r for r in rows_meta
                if (
                    r["meta"].get("scale") == "base"
                    and r["meta"].get("hosts") == "6"
                    and r["meta"].get("vms") == "18"
                    and (
                        r["meta"].get("algorithm") == "RR"
                        or (r["meta"].get("algorithm") == "EATA" and r["meta"].get("thr") == "0.80")
                    )
                )
            ]
            use_rows = rows_focused if rows_focused else rows_meta
        else:
            use_rows = rows_meta

        g = group_by_algorithm(use_rows)
        version = name.replace("experiment_results_", "").replace(".csv", "")
        version_labels.append(f"{version} RR")
        makespan_values.append(metric_avg(g["RR"], "makespan_seconds"))
        energy_values.append(metric_avg(g["RR"], "total_energy_kwh"))
        version_labels.append(f"{version} EATA")
        makespan_values.append(metric_avg(g["EATA"], "makespan_seconds"))
        energy_values.append(metric_avg(g["EATA"], "total_energy_kwh"))

    bar_chart_svg(
        "Sredni makespan - porownanie wersji eksperymentu",
        version_labels,
        makespan_values,
        os.path.join(OUT_DIR, "04_makespan_versions.svg"),
        "Czas [s]",
        x_label_rotation=-45,
        margin_bottom=165,
    )
    bar_chart_svg(
        "Srednie zuzycie energii - porownanie wersji eksperymentu",
        version_labels,
        energy_values,
        os.path.join(OUT_DIR, "05_energy_versions.svg"),
        "Energia [kWh]",
        x_label_rotation=-45,
        margin_bottom=165,
    )


if __name__ == "__main__":
    main()
