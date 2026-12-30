#!/usr/bin/env python3
"""核对框架 POM、Compose 镜像和单体构建示例的版本。"""

import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BOMS = (
    "tuoyu-api/tuoyu-api-bom/pom.xml",
    "tuoyu-framework/tuoyu-common-bom/pom.xml",
    "tuoyu-framework/tuoyu-common-alibaba-bom/pom.xml",
)


def revision(path):
    value = ET.parse(ROOT / path).findtext("{*}properties/{*}revision")
    if not value or not value.strip():
        raise SystemExit(f"{path} 缺少 revision")
    return value.strip()


def main():
    expected = revision("pom.xml")
    errors = []
    for path in BOMS:
        actual = revision(path)
        if actual != expected:
            errors.append(f"{path} 的 revision 为 {actual}，预期 {expected}")

    for stack in ("core", "full", "monolith", "extras"):
        path = f"deploy/docker/compose-{stack}.yml"
        images = re.findall(r"""^\s*image:\s*["']?(tuoyu/tuoyu-[\w-]+)(?::([^\s"'#]+))?""",
                            (ROOT / path).read_text(encoding="utf-8"), re.MULTILINE)
        if not images:
            errors.append(f"{path} 未找到框架镜像")
        for image, tag in images:
            if tag != expected:
                errors.append(f"{path} 的 {image} 标签为 {tag or '空'}，预期 {expected}")

    path = "tuoyu-boot/tuoyu-boot-all/Dockerfile"
    example = (ROOT / path).read_text(encoding="utf-8")
    if f"-t tuoyu/tuoyu-boot-all:{expected} " not in example:
        errors.append(f"{path} 的构建示例应使用 {expected}")
    if errors:
        raise SystemExit("\n".join(errors))
    print(f"框架版本一致：{expected}")


if __name__ == "__main__":
    main()
