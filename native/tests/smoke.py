"""Offscreen native ABI smoke test; not a Minecraft integration test."""
import ctypes as c
import os
from pathlib import Path
os.environ.setdefault('SDL_VIDEO_DRIVER', 'offscreen')
lib = c.CDLL(str(Path(__file__).resolve().parents[1] / 'build/libglfw_sdl.so'))
lib.glfwGetVersionString.restype = c.c_char_p
assert b'SDL3 backport' in lib.glfwGetVersionString()
assert lib.glfwInit() == 1
lib.glfwCreateWindow.argtypes = [c.c_int,c.c_int,c.c_char_p,c.c_void_p,c.c_void_p]
lib.glfwCreateWindow.restype = c.c_void_p
window = lib.glfwCreateWindow(320,240,b'SDL smoke',None,None)
assert window, 'OpenGL window creation failed'
for name in ['glfwMakeContextCurrent','glfwSwapBuffers','glfwDestroyWindow']:
    getattr(lib,name).argtypes = [c.c_void_p]
lib.glfwMakeContextCurrent(window)
lib.glfwGetProcAddress.argtypes = [c.c_char_p]
lib.glfwGetProcAddress.restype = c.c_void_p
assert lib.glfwGetProcAddress(b'glGetString')
lib.glfwGetWindowSize.argtypes = [c.c_void_p,c.POINTER(c.c_int),c.POINTER(c.c_int)]
w,h=c.c_int(),c.c_int()
lib.glfwGetWindowSize(window,c.byref(w),c.byref(h))
assert (w.value,h.value)==(320,240)
lib.glfwPollEvents()
lib.glfwSwapBuffers(window)
lib.glfwDestroyWindow(window)
lib.glfwTerminate()
print('PASS: SDL init, GL window/context, function lookup, size, events, swap, cleanup')
