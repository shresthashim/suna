"""Extract Suna's numeric AndroidX measurements without paths, traces or device info."""
import argparse
import json
import math
from pathlib import Path

LAUNCHES = ("coldUncompiled", "coldStart", "warmStart")
SCALARS = ("minimum", "maximum", "median", "coefficientOfVariation")
PERCENTILES = ("P50", "P90", "P95", "P99")


def number(value):
    if type(value) not in (int, float) or not math.isfinite(value):
        raise ValueError("Expected a finite measurement")
    return value


def extract(document):
    result = {}
    for test in document["benchmarks"]:
        name = test["name"]
        if test["className"] != "com.suna.measure.MeasureSuna" or name not in (*LAUNCHES, "libraryFrames"):
            continue
        if name in result:
            raise ValueError(f"Duplicate result for {name}")
        count = test["repeatIterations"]
        if type(count) is not int or count <= 0:
            raise ValueError("Missing iterations")
        row = result[name] = {"repeatIterations": count, "metrics": {}, "sampledMetrics": {}}
        frames = name == "libraryFrames"
        for key in (("frameCount", "frameDurationCpuMs", "frameOverrunMs") if frames
                    else ("timeToFullDisplayMs", "timeToInitialDisplayMs")):
            sampled = frames and key != "frameCount"
            group = "sampledMetrics" if sampled else "metrics"
            source = test[group][key]
            if len(source["runs"]) != count:
                raise ValueError(f"Incomplete iteration list for {name}.{key}")
            fields = PERCENTILES if sampled else SCALARS
            metric = row[group][key] = {k: number(source[k]) for k in fields}
            metric["runs"] = [
                [number(frame) for frame in run] if sampled else number(run)
                for run in source["runs"]
            ]
            if sampled and not all(metric["runs"]):
                raise ValueError(f"Found an empty frame sample for {key}")
            if sampled and list(map(len, metric["runs"])) != row["metrics"]["frameCount"]["runs"]:
                raise ValueError(f"Frame count differs for {key}")
    if len(result) != len(LAUNCHES) + 1:
        raise ValueError("Run the complete MeasureSuna class before exporting timings")
    return result


def summary(results):
    for name in LAUNCHES:
        metric = results[name]["metrics"]
        initial = metric["timeToInitialDisplayMs"]["median"]
        full = metric["timeToFullDisplayMs"]
        print(f"{name} · initial {initial:.1f} ms · full {full['median']:.1f} ms "
              f"({full['minimum']:.1f}–{full['maximum']:.1f})")
    frames = results["libraryFrames"]
    print(f"{sum(frames['metrics']['frameCount']['runs']):g} frames")
    for name, metric in frames["sampledMetrics"].items():
        print(name, " · ".join(f"{field} {metric[field]:.1f}" for field in PERCENTILES))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="AndroidX benchmarkData.json")
    parser.add_argument("output", type=Path, help="New file for numeric samples")
    args = parser.parse_args()
    try:
        results = extract(json.loads(args.input.read_text(encoding="utf-8")))
        with args.output.open("x", encoding="utf-8") as dest:
            json.dump(results, dest, indent=2, allow_nan=False)
            dest.write("\n")
        summary(results)
    except (TypeError, KeyError, ValueError, OSError) as error:
        parser.error(str(error))
