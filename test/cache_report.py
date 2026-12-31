"""Summarize --cache logs. Export numeric data only, never requests or credentials."""
from argparse import ArgumentParser
import csv
from dataclasses import dataclass
import math
from pathlib import Path
from statistics import median


@dataclass(frozen=True)
class Turn:
    number: int
    calls: int
    measured: int
    inputs: int
    hit: int
    miss: int
    output: int
    total: int
    first: int
    finish: int

    @property
    def peak(self):
        # DeepSeek Flash, CNY per million tokens as of 2026-12-31.
        return (self.hit * 0.04 + self.miss * 2 + self.output * 8) / 1_000_000


def read_log(filename, complete=True):
    rows = []
    checks = []
    for line in Path(filename).read_text(encoding="utf-8").splitlines():
        if line.startswith("CHECK "):
            checks.append(line.split()[1])
        if not line.startswith("METRIC "):
            continue
        f = line.split()
        if len(f) != 13 or f[-2:] != ["deepseek-flash", "low"]:
            raise ValueError("Use --cache Flash low logs with per-turn metrics")
        r = Turn(*map(int, f[1:11]))
        if (r.number != len(rows) + 1 or r.hit + r.miss != r.inputs or
                r.inputs + r.output != r.total or r.calls != r.measured or
                r.calls <= 0 or r.inputs <= 0 or min(r.hit, r.miss, r.output) < 0 or
                not 0 < r.first <= r.finish):
            raise ValueError(f"Missing or inconsistent usage at turn {r.number}")
        rows.append(r)
    if complete and len(rows) != 334:
        raise ValueError(f"Expected 334 turns, got {len(rows)}")
    return rows, sorted(set(map(int, checks)))


def latency(values):
    values = sorted(values)
    return median(values), values[math.ceil(0.95 * len(values)) - 1]


def stats(rows):
    sums = {key: sum(getattr(r, key) for r in rows)
            for key in ("calls", "measured", "inputs", "hit", "miss", "output", "total", "peak")}
    sums.update(n=len(rows), rate=sums["hit"] / sums["inputs"],
                avg_miss=sums["miss"] / len(rows),
                first=latency(r.first for r in rows),
                finish=latency(r.finish for r in rows))
    return sums


def summary(rows):
    s = stats(rows)
    return (f'{s["n"]} 轮，{s["calls"]} 次请求，输入 {s["inputs"]:,}，命中 {s["hit"]:,} '
            f'({s["rate"]:.2%})，未命中 {s["miss"]:,}，平均每轮未命中 {s["avg_miss"]:.1f}。'
            f'输出 {s["output"]:,}。首字中位数 / P95 为 {s["first"][0]:g} / {s["first"][1]} ms，'
            f'完整回复为 {s["finish"][0]:g} / {s["finish"][1]} ms。'
            f'估算空闲 ¥{s["peak"]/2:.4f}，高峰 ¥{s["peak"]:.4f}。')


def phase(n):
    return ("短聊" if n <= 300 else "300轮重启" if n <= 313 else
            "12300轮重启" if n <= 326 else "换问法" if n <= 331 else "主体和未知细节")


def export(suites, target):
    with Path(target).open("w", encoding="utf-8-sig", newline="") as f:
        table = csv.writer(f)
        table.writerow(("组", "轮次", "场景", "请求数", "返回明细数", "输入", "命中", "未命中",
                        "命中率", "输出", "总计", "首字毫秒", "完整回复毫秒",
                        "估算空闲元", "估算高峰元", "检查标记"))
        for index, (rows, checks) in enumerate(suites, start=1):
            for r in rows:
                table.writerow((index, r.number, phase(r.number), r.calls, r.measured,
                                r.inputs, r.hit, r.miss, f"{r.hit / r.inputs:.5%}", r.output,
                                r.total, r.first, r.finish, f"{r.peak / 2:.8f}", f"{r.peak:.8f}",
                                int(r.number in checks)))


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("logs", type=Path, nargs="+")
    parser.add_argument("--csv", type=Path)
    args = parser.parse_args()
    suites = []
    for i, path in enumerate(args.logs, start=1):
        rows, checks = read_log(path)
        suites.append((rows, checks))
        print(f"第 {i} 组　{path.name}　需检查的轮次 {checks or '无'}")
        for part in (rows, rows[:300], rows[300:]):
            print(summary(part))
    if args.csv:
        export(suites, args.csv)
