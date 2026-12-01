"""Test bundled JAR extraction and LWJGL startup with no library override."""
import os, sys, subprocess
from pathlib import Path
root=Path(__file__).resolve().parents[2]
cache=Path.home()/'.gradle/caches/modules-2/files-2.1'
jars=[Path(sys.argv[1]).resolve()]
for module in ['lwjgl','lwjgl-glfw','lwjgl-opengl']:
    jars.extend((cache/'org.lwjgl'/module/'3.3.3').glob('*/*.jar'))
jars.extend((cache/'net.neoforged.fancymodloader/loader/4.0.45').glob('*/*.jar'))
subprocess.run([os.environ.get('JAVA','java'),'-cp',os.pathsep.join(map(str,jars)),str(root/'native/tests/DropInSmoke.java')],env={**os.environ,'SDL_VIDEO_DRIVER':'offscreen'},check=True)
