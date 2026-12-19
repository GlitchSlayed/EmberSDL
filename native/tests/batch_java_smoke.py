"""Run after Gradle build; exercises the four LWJGL API baselines, not Mixins."""
import os, subprocess, sys
from pathlib import Path
root = Path(__file__).resolve().parents[2]
cache = Path(os.environ.get('GRADLE_USER_HOME', str(Path.home()/'.gradle'))) / 'caches/modules-2/files-2.1/org.lwjgl'
for version in ('3.2.2', '3.3.1', '3.3.3', '3.4.1'):
    jars = []
    for module in ('lwjgl', 'lwjgl-glfw'):
        names = {f'{module}-{version}.jar', f'{module}-{version}-natives-linux.jar'}
        matches = [p for p in (cache/module/version).glob('*/*.jar') if p.name in names]
        assert any(p.name == f'{module}-{version}.jar' for p in matches), f'Build all variants first: missing {module} {version}'
        jars += matches
    cp = os.pathsep.join(map(str, [root/'common/build/classes/java/main'] + jars))
    print(f'Testing LWJGL {version}', flush=True)
    for args in ([], ['ixeris-compatibility']):
        subprocess.run([os.environ.get('JAVA', 'java'), '-cp', cp,
            '-Dorg.lwjgl.glfw.libname=' + str(Path(sys.argv[1]).resolve()),
            str(root/'native/tests/BatchJavaSmoke.java'), *args],
            env={**os.environ, 'SDL_VIDEO_DRIVER': 'offscreen'}, check=True)
