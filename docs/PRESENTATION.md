# Frame presentation and input

**Recommended starting point:** use the defaults below, keep Minecraft's normal
FPS cap, and change one variable at a time. Immediate mode can tear; a GPU fence
may cost more than it saves. No universal fastest profile has been measured.

## Configuration

Close Minecraft before editing `config/ember-sdl.properties`. File-only adapters
create the file on first activation and read changes at startup. The four mapped
clients expose the same controls in the Ember screen. Save applies live options
and retains unknown keys. Cancel leaves the previous settings alone. A malformed
properties escape prevents overwrite. Reset presentation does not change the
monitor or batch preference.

```properties
swapMode=game
adaptiveVsync=false
gpuQueueLimit=false
queueWaitMs=50
presentationStats=false
waylandDoubleBuffer=true
x11BypassCompositor=true
fullscreenDisplay=0
batchedInput=false
```

| Setting | Behavior |
|---|---|
| `swapMode` | `game` follows Minecraft's interval. `sync` always requests 1. `immediate` always requests 0. A rejected forced override retries the original game request when different. No mode changes the game's FPS cap. |
| `adaptiveVsync` | Only changes a normal `game` request of 1 to -1. When SDL rejects -1, retry 1. A game request of 0 stays off. Adaptive swap is not variable-refresh negotiation. |
| `gpuQueueLimit` | Place a GL sync object after rendering, swap once, then wait for that rendering fence. Off by default. No busy spin, forced `glFinish`, second swap or second frame cap. |
| `queueWaitMs` | Clamp to 1–50 one-millisecond wait attempts. This is a timeout budget, **not** an added delay or a guaranteed wall-clock upper bound. A signaled fence returns immediately. |
| `presentationStats` | Opt in to status and 300-frame CPU timing reports. Disable when collecting final performance numbers. |
| `waylandDoubleBuffer` | Restart. Request SDL's submit-before-wait path on Wayland. Does not force a backend or swapchain depth. |
| `x11BypassCompositor` | Restart. Ask an X11 window manager for compositor bypass. True mirrors SDL's default. A window manager may ignore it. |
| `fullscreenDisplay` | 0: current display on Wayland, otherwise Minecraft's choice. 1: current. 2: primary. 3: Minecraft's choice. Applies on the next fullscreen transition. |
| `batchedInput` | Off by default. Try on a dedicated profile after baseline measurements. Not available on the Forge 1.16.5 service. Ixeris always wins over the preference or JVM override. |

The swap request and queue fence are independent. To avoid tearing, try normal
VSync before adaptive or immediate. To test reduced render-ahead with VSync
unchanged, only set `gpuQueueLimit=true`. On an overloaded GPU the wait can
reduce throughput. A missing GL entry point, fence creation failure, wait failure
or timeout disables limiting on that context. Change the budget or toggle
the limiter to retry. A short timeout is not inherently faster: it may simply
disable the feature.

## What the status means

The native side remembers the game's most recent interval per window. Controller
changes are consumed on a current context; no GL calls are issued merely because
a file-only adapter started on a loader thread. The mapped settings screen also
reapplies Minecraft's current VSync value after Save. Reopen the screen to inspect
the result. Explicit SDL environment overrides take priority over Ember's two
startup hints; the Linux hint bytes are staged beside the private extracted .so
before SDL video initialization.

- `game`, `requested`, `effective`: Minecraft's input, Ember's first request,
  and [SDL's reported swap interval](https://wiki.libsdl.org/SDL3/SDL_GL_GetSwapInterval).
  `?` / `INT_MIN` means not reported. A reported 0 is a real value, not an error.
- Mode codes: 0 follows the game, 1 forces sync, 2 requests immediate. Fallback
  codes: 0 accepted, 1 adaptive → sync, 2 override → game, 3 rejected, 4 SDL
  reported a different value than the accepted request. A rejection remains a
  GLFW platform error if both attempts fail.
- Queue codes: 0 off, 1 requested and not yet failed, -1 unavailable on this
  context. The hint fields report configuration, not compositor compliance.
- The enabled log shows CPU **microseconds** spent inside SDL swap and the
  separate post-swap wait, with means and peaks over 300 successful frames.
  These numbers omit rendering, OS scheduling outside the calls, scanout and
  display response. Do not add them together and call it input latency.
  See [SDL's swap API](https://wiki.libsdl.org/SDL3/SDL_GL_SetSwapInterval).

## Where the frame actually goes

| Driver | What this OpenGL shim can do | What it cannot promise |
|---|---|---|
| Linux / Wayland | [SDL 3.2.28's Wayland EGL code](https://github.com/libsdl-org/SDL/blob/release-3.2.28/src/video/wayland/SDL_waylandopengles.c#L96) can submit before waiting on the frame callback. | The compositor still controls visibility and direct scanout. An interval of 0 is not proof that synchronization has been disabled everywhere. |
| Linux / X11 | Request [`_NET_WM_BYPASS_COMPOSITOR`](https://wiki.libsdl.org/SDL3/SDL_HINT_VIDEO_X11_NET_WM_BYPASS_COMPOSITOR); try fullscreen and windowed separately. | No forced unredirect or guaranteed behavior through XWayland. |
| Windows | Use [SDL's WGL swap](https://github.com/libsdl-org/SDL/blob/release-3.2.28/src/video/windows/SDL_windowsopengl.c) with the chosen interval and optional GL fence. | [DXGI flip model](https://learn.microsoft.com/en-us/windows/win32/direct3ddxgi/for-best-performance--use-dxgi-flip-model) needs a DXGI swapchain. A WGL hint cannot supply one. |
| macOS | Use [SDL's Cocoa OpenGL presentation](https://github.com/libsdl-org/SDL/blob/release-3.2.28/src/video/cocoa/SDL_cocoaopengl.m) and expose the borrowed [NSWindow contentView](https://developer.apple.com/documentation/appkit/nswindow/contentview) expected by newer LWJGL. | This does not turn an OpenGL context into a [CAMetalLayer](https://developer.apple.com/documentation/quartzcore/cametallayer). |

A new Direct3D, Metal or Vulkan swapchain would require actual resource handoff,
synchronization, resize and color-space management. Copying a completed GL frame
into a second backend can add latency. This change keeps the renderer's framebuffer
and GL context intact. Vulkan capability probes return unsupported rather than
advertising an unavailable rendering path.

## A/B protocol

1. Use the same world copy, camera path, render distance, resolution, refresh
   rate, driver, FPS cap, power state and renderer. Warm shader and chunk caches.
   Record driver overrides and VRR state. Use a separate profile per renderer.
2. Compare stock GLFW (`-Dsdlbackport.disabled=true` or remove Ember), default
   Ember, then exactly one changed setting. Start with interval only, then
   repeat with the fence on. Test Wayland and X11 in separate sessions. Restart
   for startup hint changes. Test fullscreen and windowed separately.
3. Verify the reported driver, interval and fallback before sampling. Alternate
   A/B order for at least five 60-second measured runs each after warmup. Compare
   median, p95 and p99 frame times, 1% lows, GPU utilization, stutter and visible
   tearing. Repeat with diagnostics off for the frame-time comparison.
4. For input-to-photon use a synchronized input signal and high-speed camera or
   equivalent hardware measuring the same screen region. For direct scanout
   use compositor/OS diagnostics. Neither signal is inferred from SDL logs.
5. Exercise focus changes, multi-monitor fullscreen, DPI, vsync toggles, resize
   and exit. Disable the last change on regressions, then repeat with [each
   compatible optional renderer](RENDERERS.md).
