"""The release tooling and Stonecutter consume the same target manifest."""
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


@dataclass(frozen=True)
class Target:
    name: str
    kind: str
    java: int
    loader_version: str
    lwjgl: str

    @property
    def loader(self):
        return self.name.split('-', 1)[0]

    @property
    def minecraft(self):
        return self.name.split('-', 1)[1]

    @property
    def nested(self):
        return self.kind != "service" and self.loader != "fabric"

    @property
    def entry(self):
        if self.kind == "service":
            return "forge16"
        return "forge18" if self.loader == "forge" else self.loader

    def artifact(self):
        candidates = [path for path in (ROOT / self.name / "build/libs").glob("EmberSDL-*.jar")
                      if not path.name.endswith(("-sources.jar", "-dev.jar"))]
        if len(candidates) != 1:
            raise RuntimeError(f"{self.name}: expected one built JAR, got {candidates}; clean first")
        return candidates[0]


def targets():
    result = {}
    for row in (ROOT / "gradle/targets.properties").read_text().splitlines():
        if not row or row.startswith("#"):
            continue
        name, spec = row.split("=")
        kind, level, version, lwjgl = spec.split("|")
        if name in result or kind not in {"full", "service", "bridge"}:
            raise ValueError(row)
        result[name] = Target(name, kind, int(level), version, lwjgl)
    return result
