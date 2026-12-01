"""Run after Gradle has resolved Minecraft's LWJGL 3.3.3 dependencies.
Set JAVA to a full JDK 21 java executable when the system Java is only a JRE.
"""
import os
from pathlib import Path
import subprocess
root = Path(__file__).resolve().parents[2]
cache = Path(os.environ.get('GRADLE_USER_HOME', str(Path.home()/'.gradle')))
modules = ['lwjgl', 'lwjgl-glfw', 'lwjgl-opengl']
jars = [p for m in modules for p in (cache/'caches/modules-2/files-2.1/org.lwjgl'/m/'3.3.3').glob('*/*.jar')]
assert len(jars) >= 6, 'Resolve LWJGL dependencies with Gradle first'
subprocess.run([os.environ.get('JAVA', 'java'), '-cp', os.pathsep.join(map(str,jars)),
 '-Dorg.lwjgl.glfw.libname='+str(root/'native/build/libglfw_sdl.so'),
 str(root/'native/tests/LwjglSmoke.java')], env={**os.environ,'SDL_VIDEO_DRIVER':'offscreen'}, check=True)
