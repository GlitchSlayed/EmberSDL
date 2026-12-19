#if defined(__linux__) && !defined(_GNU_SOURCE)
#define _GNU_SOURCE
#endif
#define GLFW_INCLUDE_NONE
#include "glfw3.h"
#include <SDL3/SDL.h>
#include <stdlib.h>
#include "queue_limiter.h"
#include "linux_hints.h"
struct GLFWwindow {
 EmberQueue queue;
 EmberInterval interval;
 EmberTimings timings;
 int settings_generation, queue_generation;
 bool stats_announced;
 void* batch_expected[4];
 int auto_iconify, focus_on_show;
 int size_valid,fb_valid,scale_valid,last_w,last_h,last_fw,last_fh;
 float last_scale;
 SDL_Window*s; SDL_GLContext ctx; int close,cursor,context_major,context_minor; void*user;
 GLFWwindowsizefun size; GLFWframebuffersizefun fb; GLFWwindowposfun pos; GLFWwindowfocusfun focus; GLFWwindowclosefun closing;
 GLFWwindowiconifyfun iconify; GLFWwindowmaximizefun maximize; GLFWwindowrefreshfun refresh; GLFWwindowcontentscalefun scale; GLFWdropfun drop; GLFWcharmodsfun charmods; GLFWkeyfun key; GLFWcharfun character; GLFWcursorposfun motion; GLFWcursorenterfun enter; GLFWmousebuttonfun button; GLFWscrollfun scroll;
 struct GLFWwindow*next; double mx,my;
};
static GLFWwindow*windows;
static bool batch_active;
static int batch_budget;
#define BATCH_PASS_LIMIT 16384
#define BATCH_CHUNK_LIMIT 256
#if defined(_MSC_VER)
#define THREAD_LOCAL __declspec(thread)
#else
#define THREAD_LOCAL _Thread_local
#endif
static THREAD_LOCAL GLFWwindow*current;
static int reverse_keys[GLFW_KEY_LAST + 1];
#include "keymap.h"
static SDL_AtomicInt adaptive_vsync;
static bool configured;
static SDL_AtomicInt swap_mode, settings_generation, queue_generation, measure;
static SDL_AtomicInt wait_budget_ms = {50};
static SDL_AtomicInt queue_enabled;
static int fullscreen_policy; /* 0 auto, 1 current, 2 primary, 3 application */

static GLFWerrorfun errorcb;
static double time_offset;
/* GLFW owns one SDL video reference. Init/terminate are main-thread operations. */
static bool video_acquired;
static THREAD_LOCAL int last_error;
static THREAD_LOCAL const char *last_description;
static THREAD_LOCAL char platform_description[1024];
static int visible=1,resizable=1,major=1,minor=0;
static int profile=GLFW_OPENGL_ANY_PROFILE, forward_compat, debug_context;
static int srgb, samples, decorated=1;
static int auto_iconify_hint=1, focus_on_show_hint=1;
static THREAD_LOCAL char attribute_error[128];
static char *x11_class_hint, *x11_instance_hint, *wayland_app_id_hint, *cocoa_frame_hint;

static void clear_string_hints(void) {
    SDL_free(x11_class_hint); x11_class_hint = NULL;
    SDL_free(x11_instance_hint); x11_instance_hint = NULL;
    SDL_free(wayland_app_id_hint); wayland_app_id_hint = NULL;
    SDL_free(cocoa_frame_hint); cocoa_frame_hint = NULL;
}

/* SDL 3.2 copies the app ID during window creation. Apply only the active
   platform's hint, restoring the process hint immediately afterward. */
static SDL_Window *create_window_with_identity(const char *title, int width, int height, SDL_WindowFlags flags) {
    const char *driver = SDL_GetCurrentVideoDriver();
    const char *identity = NULL;
    if (driver && SDL_strcmp(driver, "wayland") == 0) identity = wayland_app_id_hint;
    if (driver && SDL_strcmp(driver, "x11") == 0) identity = x11_class_hint;
    if (!identity || !*identity) return SDL_CreateWindow(title, width, height, flags);

    const char *previous = SDL_GetHint(SDL_HINT_APP_ID);
    char *saved = previous ? SDL_strdup(previous) : NULL;
    if (previous && !saved) { SDL_SetError("Out of memory saving SDL app ID"); return NULL; }
    /* Explicit SDL environment overrides retain priority. */
    bool changed = SDL_SetHint(SDL_HINT_APP_ID, identity);
    SDL_Window *window = SDL_CreateWindow(title, width, height, flags);
    if (changed) SDL_SetHint(SDL_HINT_APP_ID, saved);
    SDL_free(saved);
    return window;
}

static void platform_error_at(const char *operation) {
    /* SDL may overwrite its thread's error on the next call. Snapshot it first. */
    char detail[768];
    SDL_strlcpy(detail, SDL_GetError(), sizeof(detail));
    SDL_snprintf(platform_description, sizeof(platform_description), "%s: %s (SDL video %s)",
                 operation, detail, SDL_WasInit(SDL_INIT_VIDEO) ? "active" : "inactive");
    last_error = GLFW_PLATFORM_ERROR;
    last_description = platform_description;
    if (errorcb) errorcb(last_error, last_description);
}
#define platform_error() platform_error_at(__func__)

GLFWAPI int glfwInit(void) {
    if (video_acquired) return GLFW_TRUE;
    /* Submit before waiting on Wayland. DEFAULT priority preserves env overrides.
       Other desktop drivers ignore this SDL hint. Never force a video driver. */
    bool wayland = true, x11 = true;
#if defined(__linux__)
    ember_linux_hints(&wayland, &x11);
    SDL_SetHintWithPriority(SDL_HINT_VIDEO_X11_NET_WM_BYPASS_COMPOSITOR, x11 ? "1" : "0", SDL_HINT_DEFAULT);
#endif
    SDL_SetHintWithPriority(SDL_HINT_VIDEO_DOUBLE_BUFFER, wayland ? "1" : "0", SDL_HINT_DEFAULT);
    SDL_SetHintWithPriority(SDL_HINT_MOUSE_RELATIVE_WARP_MOTION, "0", SDL_HINT_DEFAULT);
    /* GLFW exposes these policies per window. Disable SDL's process-wide
       automatic actions and apply the window's policy below. */
    SDL_SetHintWithPriority(SDL_HINT_VIDEO_MINIMIZE_ON_FOCUS_LOSS, "0", SDL_HINT_OVERRIDE);
    SDL_SetHintWithPriority(SDL_HINT_WINDOW_ACTIVATE_WHEN_SHOWN, "0", SDL_HINT_OVERRIDE);
    if (!configured) SDL_SetAtomicInt(&adaptive_vsync, SDL_GetHintBoolean("SDL_BACKPORT_ADAPTIVE_VSYNC", false));
    for (int k = 0; k <= GLFW_KEY_LAST; ++k) reverse_keys[k] = -1;
    for (int sc = 0; sc < SDL_SCANCODE_COUNT; ++sc) {
        int k = keymap((SDL_Scancode)sc);
        if (k >= 0 && k <= GLFW_KEY_LAST) reverse_keys[k] = sc;
    }
    if (SDL_InitSubSystem(SDL_INIT_VIDEO)) {
        video_acquired = true;
        return GLFW_TRUE;
    }
    platform_error();
    return 0;
}
GLFWAPI void glfwTerminate(void) {
    if (!video_acquired) return;
    clear_string_hints();
    batch_active = false;
    batch_budget = 0;
    while (windows) glfwDestroyWindow(windows);
    current = NULL;
    video_acquired = false;
    configured = false;
    glfwDefaultWindowHints();
    SDL_QuitSubSystem(SDL_INIT_VIDEO);
}
GLFWAPI GLFWerrorfun glfwSetErrorCallback(GLFWerrorfun cb){GLFWerrorfun old=errorcb;errorcb=cb;return old;}
GLFWAPI int glfwGetError(const char**s){if(s)*s=last_description;int e=last_error;last_error=0;last_description=NULL;return e;}
GLFWAPI void glfwInitHint(int h,int v){}
GLFWAPI const char*glfwGetVersionString(void){return "3.4 SDL3 backport experimental";}
GLFWAPI void glfwGetVersion(int*a,int*b,int*c){if(a)*a=3;if(b)*b=4;if(c)*c=0;}
GLFWAPI void glfwDefaultWindowHints(void){clear_string_hints();auto_iconify_hint=focus_on_show_hint=1;visible=resizable=decorated=1;major=1;minor=0;profile=GLFW_OPENGL_ANY_PROFILE;forward_compat=debug_context=srgb=samples=0;}
GLFWAPI void glfwWindowHint(int h,int v){switch(h){case GLFW_OPENGL_PROFILE:profile=v;break;
case GLFW_OPENGL_FORWARD_COMPAT:forward_compat=v;break;
case GLFW_OPENGL_DEBUG_CONTEXT:debug_context=v;break;
case GLFW_SRGB_CAPABLE:srgb=v;break;
case GLFW_SAMPLES:samples=v;break;
case GLFW_AUTO_ICONIFY:auto_iconify_hint=!!v;break;
case GLFW_FOCUS_ON_SHOW:focus_on_show_hint=!!v;break;
case GLFW_DECORATED:decorated=v;break;
case GLFW_VISIBLE:visible=v;break;case GLFW_RESIZABLE:resizable=v;break;case GLFW_CONTEXT_VERSION_MAJOR:major=v;break;case GLFW_CONTEXT_VERSION_MINOR:minor=v;break;}}
GLFWAPI GLFWwindow*glfwCreateWindow(int w,int h,const char*t,GLFWmonitor*m,GLFWwindow*share){
 SDL_Window *previous_window=SDL_GL_GetCurrentWindow();
 SDL_GLContext previous_context=SDL_GL_GetCurrentContext();
 SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION,major);SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION,minor);SDL_GL_SetAttribute(SDL_GL_CONTEXT_PROFILE_MASK,profile==GLFW_OPENGL_CORE_PROFILE?SDL_GL_CONTEXT_PROFILE_CORE:profile==GLFW_OPENGL_COMPAT_PROFILE?SDL_GL_CONTEXT_PROFILE_COMPATIBILITY:0);
 SDL_GL_SetAttribute(SDL_GL_CONTEXT_FLAGS,(forward_compat?SDL_GL_CONTEXT_FORWARD_COMPATIBLE_FLAG:0)|(debug_context?SDL_GL_CONTEXT_DEBUG_FLAG:0));
 SDL_GL_SetAttribute(SDL_GL_FRAMEBUFFER_SRGB_CAPABLE,srgb);
 SDL_GL_SetAttribute(SDL_GL_MULTISAMPLEBUFFERS,samples>0?1:0);
 SDL_GL_SetAttribute(SDL_GL_MULTISAMPLESAMPLES,samples>0?samples:0);SDL_GL_SetAttribute(SDL_GL_DOUBLEBUFFER,1);SDL_GL_SetAttribute(SDL_GL_DEPTH_SIZE,24);
 if(share){SDL_GL_MakeCurrent(share->s,share->ctx);SDL_GL_SetAttribute(SDL_GL_SHARE_WITH_CURRENT_CONTEXT,1);}else SDL_GL_SetAttribute(SDL_GL_SHARE_WITH_CURRENT_CONTEXT,0);
 GLFWwindow*p=calloc(1,sizeof(*p));if(!p)return NULL;p->auto_iconify=auto_iconify_hint;p->focus_on_show=focus_on_show_hint;p->s=create_window_with_identity(t,w,h,SDL_WINDOW_OPENGL|SDL_WINDOW_HIGH_PIXEL_DENSITY|(visible?0:SDL_WINDOW_HIDDEN)|(resizable?SDL_WINDOW_RESIZABLE:0)|(decorated?0:SDL_WINDOW_BORDERLESS)|(m?SDL_WINDOW_FULLSCREEN:0));
 if(p->s)p->ctx=SDL_GL_CreateContext(p->s);if(!p->s||!p->ctx){platform_error();if(p->s)SDL_DestroyWindow(p->s);SDL_GL_MakeCurrent(previous_window,previous_context);free(p);return NULL;}
 SDL_GL_GetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION,&p->context_major);
 SDL_GL_GetAttribute(SDL_GL_CONTEXT_MINOR_VERSION,&p->context_minor);
 SDL_GL_MakeCurrent(previous_window,previous_context);
 SDL_SetPointerProperty(SDL_GetWindowProperties(p->s),"sdlbackport.window",p);
 SDL_StartTextInput(p->s);p->cursor=GLFW_CURSOR_NORMAL;p->next=windows;windows=p;if(visible&&p->focus_on_show)SDL_RaiseWindow(p->s);return p;
}
GLFWAPI void glfwDestroyWindow(GLFWwindow *window) {
    if (!window) return;
    GLFWwindow **link = &windows;
    while (*link && *link != window) link = &(*link)->next;
    if (!*link) return;
    *link = window->next;
    if (current == window) current = NULL;
    SDL_GL_DestroyContext(window->ctx);
    SDL_DestroyWindow(window->s);
    free(window);
}
GLFWAPI void glfwMakeContextCurrent(GLFWwindow*p){if(SDL_GL_MakeCurrent(p?p->s:NULL,p?p->ctx:NULL))current=p;else platform_error();}
GLFWAPI GLFWwindow*glfwGetCurrentContext(void){return current;}
GLFWAPI GLFWglproc glfwGetProcAddress(const char*n){return (GLFWglproc)SDL_GL_GetProcAddress(n);}
GLFWAPI int glfwExtensionSupported(const char*n){return SDL_GL_ExtensionSupported(n);}
GLFWAPI void glfwSDLSetQueueLimit(int enabled) {
    if (SDL_SetAtomicInt(&queue_enabled, !!enabled) != !!enabled)
        SDL_AddAtomicInt(&queue_generation, 1);
}

/* Additive v1 extension ABI. No swap settings are applied on a loader thread:
   each current context consumes changed policy at the next present. */
GLFWAPI void glfwSDLSetPresentation(int option, int value) {
    if (option == 0 && value >= EMBER_GAME && value <= EMBER_IMMEDIATE) {
        if (SDL_SetAtomicInt(&swap_mode, value) != value) SDL_AddAtomicInt(&settings_generation, 1);
    } else if (option == 1) {
        int budget = ember_wait_budget(value);
        if (SDL_SetAtomicInt(&wait_budget_ms, budget) != budget) SDL_AddAtomicInt(&queue_generation, 1);
    } else if (option == 2) {
        SDL_SetAtomicInt(&measure, !!value);
    }
}

GLFWAPI int glfwSDLGetPresentation(int field) {
    EmberInterval *s = current && current->interval.initialized ? &current->interval : NULL;
    switch (field) {
        case 0: return SDL_GetAtomicInt(&swap_mode);
        case 1: return s ? s->requested : EMBER_INTERVAL_UNKNOWN;
        case 2: return s ? s->effective : EMBER_INTERVAL_UNKNOWN;
        case 3: return s ? s->fallback : EMBER_INTERVAL_UNKNOWN;
        case 4: return SDL_GetAtomicInt(&wait_budget_ms);
        case 5: return SDL_GetAtomicInt(&measure);
        case 6: return SDL_GetHintBoolean(SDL_HINT_VIDEO_DOUBLE_BUFFER, false);
        case 7: return SDL_GetHintBoolean(SDL_HINT_VIDEO_X11_NET_WM_BYPASS_COMPOSITOR, true);
        case 8: return s ? s->game : EMBER_INTERVAL_UNKNOWN;
        default: return EMBER_INTERVAL_UNKNOWN;
    }
}
static bool ember_set_interval(int interval) { return SDL_GL_SetSwapInterval(interval); }
static bool ember_get_interval(int *interval) { return SDL_GL_GetSwapInterval(interval); }
static bool ember_refresh_interval(GLFWwindow *p, int game) {
    EmberInterval temporary = {0};
    EmberInterval *state = p ? &p->interval : &temporary;
    if (p) {
        // Do not mix timing samples from different VSync modes into one report.
        if (state->initialized && (game != state->game ||
                p->settings_generation != SDL_GetAtomicInt(&settings_generation))) {
            SDL_memset(&p->timings, 0, sizeof(p->timings));
            p->stats_announced = false;
        }
        p->settings_generation = SDL_GetAtomicInt(&settings_generation);
    }
    bool ok = ember_negotiate(state, game, SDL_GetAtomicInt(&swap_mode), SDL_GetAtomicInt(&adaptive_vsync) != 0,
                              ember_set_interval, p ? ember_get_interval : NULL);
    if (ok && (state->fallback != EMBER_OK || state->effective == EMBER_INTERVAL_UNKNOWN)) SDL_ClearError();
    if (SDL_GetAtomicInt(&measure))
        SDL_LogInfo(SDL_LOG_CATEGORY_APPLICATION,
            "Ember SDL presentation: game=%d requested=%d effective=%d fallback=%d (INT_MIN=unknown)",
            game, state->requested, state->effective, state->fallback);
    return ok;
}

/* Query on the render thread; -1 means this context fell back after failure. */
GLFWAPI int glfwSDLGetQueueLimitStatus(void){
    if(!SDL_GetAtomicInt(&queue_enabled))return 0;
    return current && current->queue.failed ? -1 : 1;
}
GLFWAPI void glfwSwapBuffers(GLFWwindow*p){
    GLsync fence=NULL;
    EmberQueue*q=&p->queue;
    const bool timed = SDL_GetAtomicInt(&measure) != 0;
    if (current == p && p->settings_generation != SDL_GetAtomicInt(&settings_generation)) {
        SDL_memset(&p->timings, 0, sizeof(p->timings));
        p->stats_announced = false;
        if (p->interval.initialized || SDL_GetAtomicInt(&swap_mode) != EMBER_GAME) {
            if (!ember_refresh_interval(p, p->interval.game)) platform_error();
        } else p->settings_generation = SDL_GetAtomicInt(&settings_generation);
    }
    int generation = SDL_GetAtomicInt(&queue_generation);
    if (p->queue_generation != generation) {
        p->queue_generation = generation;
        SDL_memset(&p->timings, 0, sizeof(p->timings));
        p->stats_announced = false;
        // A deliberate settings change may retry a timeout; missing GL functions must be resolved again.
        if (q->failed) SDL_memset(q, 0, sizeof(*q));
    }
    if (timed && !p->stats_announced) {
        const char *driver = SDL_GetCurrentVideoDriver();
        SDL_LogInfo(SDL_LOG_CATEGORY_APPLICATION,
            "Ember SDL active: driver=%s mode=%d game=%d requested=%d effective=%d fallback=%d "
            "limit=%d budget=%dms hintDouble=%d hintX11=%d (INT_MIN=unknown)",
            driver ? driver : "?", glfwSDLGetPresentation(0), glfwSDLGetPresentation(8),
            glfwSDLGetPresentation(1), glfwSDLGetPresentation(2), glfwSDLGetPresentation(3),
            glfwSDLGetQueueLimitStatus(), glfwSDLGetPresentation(4), glfwSDLGetPresentation(6),
            glfwSDLGetPresentation(7));
    }
    p->stats_announced = timed;
    if(SDL_GetAtomicInt(&queue_enabled) && !q->failed && SDL_GL_GetCurrentContext()==p->ctx){
        if(!q->loaded){
            q->fence=(PFNGLFENCESYNCPROC)SDL_GL_GetProcAddress("glFenceSync");
            q->wait=(PFNGLCLIENTWAITSYNCPROC)SDL_GL_GetProcAddress("glClientWaitSync");
            q->destroy=(PFNGLDELETESYNCPROC)SDL_GL_GetProcAddress("glDeleteSync");
            q->loaded=1;
            if(!q->fence||!q->wait||!q->destroy){q->failed=1;SDL_LogWarn(SDL_LOG_CATEGORY_VIDEO,"Ember SDL: GPU queue limiter unavailable; normal presentation retained");}
        }
        if(!q->failed){
            fence=q->fence(GL_SYNC_GPU_COMMANDS_COMPLETE,0);
            if(!fence){q->failed=1;SDL_LogWarn(SDL_LOG_CATEGORY_VIDEO,"Ember SDL: fence creation failed; GPU queue limiter disabled for this context");}
        }
    }
    uint64_t start = timed ? SDL_GetTicksNS() : 0;
    bool swapped=SDL_GL_SwapWindow(p->s);
    uint64_t submitted = timed ? SDL_GetTicksNS() : 0;
    if(fence){
        if(!swapped)q->destroy(fence);
        else if(!ember_wait_frame_for(q,fence,SDL_GetAtomicInt(&wait_budget_ms)))SDL_LogWarn(SDL_LOG_CATEGORY_VIDEO,"Ember SDL: GPU fence failed or timed out; queue limiter disabled for this context");
    }
    if(!swapped) { platform_error(); return; }
    if (timed) {
        EmberTimings *t = &p->timings;
        ember_sample(t, submitted - start, fence ? SDL_GetTicksNS() - submitted : 0);
        if (t->frames == 300) {
            SDL_LogInfo(SDL_LOG_CATEGORY_APPLICATION,
                "Ember SDL CPU us/300 frames: swap mean=%.2f peak=%.2f fence mean=%.2f peak=%.2f (not scanout)",
                t->swap_ns / 300000.0, t->max_swap_ns / 1000.0,
                t->wait_ns / 300000.0, t->max_wait_ns / 1000.0);
            SDL_memset(t, 0, sizeof(*t));
        }
    } else if (p->timings.frames) SDL_memset(&p->timings, 0, sizeof(p->timings));
}
GLFWAPI void glfwSwapInterval(int i) {
    if (!ember_refresh_interval(current, i)) platform_error();
}
GLFWAPI int glfwWindowShouldClose(GLFWwindow*p){return p->close;}
GLFWAPI void glfwSetWindowShouldClose(GLFWwindow*p,int v){p->close=v;}
GLFWAPI void glfwGetWindowSize(GLFWwindow*p,int*w,int*h){SDL_GetWindowSize(p->s,w,h);}
GLFWAPI void glfwGetFramebufferSize(GLFWwindow*p,int*w,int*h){SDL_GetWindowSizeInPixels(p->s,w,h);}
GLFWAPI void glfwGetWindowPos(GLFWwindow*p,int*x,int*y){SDL_GetWindowPosition(p->s,x,y);}
GLFWAPI void glfwSetWindowPos(GLFWwindow*p,int x,int y){SDL_SetWindowPosition(p->s,x,y);}
GLFWAPI void glfwSetWindowSize(GLFWwindow*p,int w,int h){SDL_SetWindowSize(p->s,w,h);}
/* LWJGL 3.4.1 eagerly resolves the getter, even on clients that only set a title. */
GLFWAPI const char *glfwGetWindowTitle(GLFWwindow *window) {
    return SDL_GetWindowTitle(window->s);
}
GLFWAPI void glfwSetWindowTitle(GLFWwindow *window, const char *title) {
    if (!SDL_SetWindowTitle(window->s, title)) platform_error();
}
GLFWAPI void glfwShowWindow(GLFWwindow *window) {
    if (!(SDL_GetWindowFlags(window->s) & SDL_WINDOW_HIDDEN)) return;
    if (!SDL_ShowWindow(window->s)) { platform_error(); return; }
    if (window->focus_on_show) SDL_RaiseWindow(window->s);
}
GLFWAPI void glfwHideWindow(GLFWwindow*p){SDL_HideWindow(p->s);}
GLFWAPI void glfwSetWindowUserPointer(GLFWwindow*p,void*u){p->user=u;}
GLFWAPI void*glfwGetWindowUserPointer(GLFWwindow*p){return p->user;}
GLFWAPI void glfwGetWindowContentScale(GLFWwindow*p,float*x,float*y){float s=SDL_GetWindowDisplayScale(p->s);if(x)*x=s;if(y)*y=s;}
GLFWAPI int glfwGetWindowAttrib(GLFWwindow*p,int a){SDL_WindowFlags f=SDL_GetWindowFlags(p->s);switch(a){case GLFW_AUTO_ICONIFY:return p->auto_iconify;case GLFW_FOCUS_ON_SHOW:return p->focus_on_show;case GLFW_CONTEXT_VERSION_MAJOR:return p->context_major;case GLFW_CONTEXT_VERSION_MINOR:return p->context_minor;case GLFW_CLIENT_API:return GLFW_OPENGL_API;case GLFW_FOCUSED:return !!(f&SDL_WINDOW_INPUT_FOCUS);case GLFW_ICONIFIED:return !!(f&SDL_WINDOW_MINIMIZED);case GLFW_VISIBLE:return !(f&SDL_WINDOW_HIDDEN);case GLFW_RESIZABLE:return !!(f&SDL_WINDOW_RESIZABLE);case GLFW_DECORATED:return !(f&SDL_WINDOW_BORDERLESS);case GLFW_MAXIMIZED:return !!(f&SDL_WINDOW_MAXIMIZED);case GLFW_FLOATING:return !!(f&SDL_WINDOW_ALWAYS_ON_TOP);case GLFW_HOVERED:return !!(f&SDL_WINDOW_MOUSE_FOCUS);default:return 0;}}
#define CB(N,F,T) GLFWAPI T glfwSet##N##Callback(GLFWwindow*p,T cb){T old=p->F;p->F=cb;return old;}
GLFWAPI GLFWwindowsizefun glfwSetWindowSizeCallback(GLFWwindow*p,GLFWwindowsizefun cb){GLFWwindowsizefun old=p->size;p->size=cb;p->size_valid=0;return old;}
GLFWAPI GLFWframebuffersizefun glfwSetFramebufferSizeCallback(GLFWwindow*p,GLFWframebuffersizefun cb){GLFWframebuffersizefun old=p->fb;p->fb=cb;p->fb_valid=0;return old;} CB(WindowPos,pos,GLFWwindowposfun)
CB(WindowFocus,focus,GLFWwindowfocusfun) CB(WindowClose,closing,GLFWwindowclosefun) 
CB(Char,character,GLFWcharfun)  CB(CursorEnter,enter,GLFWcursorenterfun)
 
#define BCB(N,F,T,I) GLFWAPI T glfwSet##N##Callback(GLFWwindow*p,T cb){T old=p->F;p->F=cb;p->batch_expected[I]=NULL;return old;}
BCB(Key,key,GLFWkeyfun,0) BCB(CursorPos,motion,GLFWcursorposfun,1)
BCB(MouseButton,button,GLFWmousebuttonfun,2) BCB(Scroll,scroll,GLFWscrollfun,3)
static int mods(SDL_Keymod m){return ((m&SDL_KMOD_SHIFT)?1:0)|((m&SDL_KMOD_CTRL)?2:0)|((m&SDL_KMOD_ALT)?4:0)|((m&SDL_KMOD_GUI)?8:0);}
static int mouse(int b){return b==1?0:b==3?1:b==2?2:b-1;}
/* Cache delivered values separately: logical size, framebuffer size and DPI
   are independent signals. Preserve A->B->A transitions and callback order. */
static void notify_size(GLFWwindow*p,int w,int h,bool pixels){
    if(pixels){
        if(!p->fb || (p->fb_valid&&p->last_fw==w&&p->last_fh==h))return;
        p->fb_valid=1;p->last_fw=w;p->last_fh=h;p->fb(p,w,h);
    }else{
        if(!p->size || (p->size_valid&&p->last_w==w&&p->last_h==h))return;
        p->size_valid=1;p->last_w=w;p->last_h=h;p->size(p,w,h);
    }
}
static void notify_scale(GLFWwindow*p,float scale){
    if(!p->scale || (p->scale_valid&&p->last_scale==scale))return;
    p->scale_valid=1;p->last_scale=scale;p->scale(p,scale,scale);
}
static void dispatch(SDL_Event*e){if(e->type==SDL_EVENT_QUIT){for(GLFWwindow*p=windows;p;p=p->next){p->close=1;if(p->closing)p->closing(p);}return;}SDL_Window*s=SDL_GetWindowFromEvent(e);if(!s)return;GLFWwindow*p=SDL_GetPointerProperty(SDL_GetWindowProperties(s),"sdlbackport.window",NULL);if(!p)return;
 switch(e->type){
 case SDL_EVENT_WINDOW_MINIMIZED:if(p->iconify)p->iconify(p,1);break;
 case SDL_EVENT_WINDOW_RESTORED:if(p->iconify)p->iconify(p,0);if(p->maximize)p->maximize(p,0);break;
 case SDL_EVENT_WINDOW_MAXIMIZED:if(p->maximize)p->maximize(p,1);break;
 case SDL_EVENT_WINDOW_EXPOSED:if(p->refresh)p->refresh(p);break;
 case SDL_EVENT_WINDOW_DISPLAY_SCALE_CHANGED:notify_scale(p,SDL_GetWindowDisplayScale(p->s));break;
 case SDL_EVENT_DROP_FILE:if(p->drop){const char*path=e->drop.data;p->drop(p,1,&path);}break;
 case SDL_EVENT_WINDOW_CLOSE_REQUESTED:p->close=1;if(p->closing)p->closing(p);break;
 case SDL_EVENT_WINDOW_RESIZED:notify_size(p,e->window.data1,e->window.data2,false);break;
 case SDL_EVENT_WINDOW_PIXEL_SIZE_CHANGED:notify_size(p,e->window.data1,e->window.data2,true);break;
 case SDL_EVENT_WINDOW_MOVED:if(p->pos)p->pos(p,e->window.data1,e->window.data2);break;
 case SDL_EVENT_WINDOW_FOCUS_GAINED:
 case SDL_EVENT_WINDOW_FOCUS_LOST:
    if (e->type == SDL_EVENT_WINDOW_FOCUS_LOST && p->auto_iconify &&
        (SDL_GetWindowFlags(p->s) & SDL_WINDOW_FULLSCREEN)) SDL_MinimizeWindow(p->s);
    if (p->focus) p->focus(p, e->type == SDL_EVENT_WINDOW_FOCUS_GAINED);
    break;
 case SDL_EVENT_WINDOW_MOUSE_ENTER:case SDL_EVENT_WINDOW_MOUSE_LEAVE:if(p->enter)p->enter(p,e->type==SDL_EVENT_WINDOW_MOUSE_ENTER);break;
 case SDL_EVENT_KEY_DOWN:case SDL_EVENT_KEY_UP:if(p->key)p->key(p,keymap(e->key.scancode),e->key.scancode,e->type==SDL_EVENT_KEY_UP?0:e->key.repeat?2:1,mods(e->key.mod));break;
 case SDL_EVENT_TEXT_INPUT:{const unsigned char*t=(const unsigned char*)e->text.text;while(*t){unsigned cp=*t++;int n=0;if(cp>=240){cp&=7;n=3;}else if(cp>=224){cp&=15;n=2;}else if(cp>=192){cp&=31;n=1;}while(n--&&*t)cp=(cp<<6)|(*t++&63);if(p->character)p->character(p,cp);if(p->charmods)p->charmods(p,cp,mods(SDL_GetModState()));}break;}
 case SDL_EVENT_MOUSE_MOTION:if(p->cursor==GLFW_CURSOR_DISABLED){p->mx+=e->motion.xrel;p->my+=e->motion.yrel;}else{p->mx=e->motion.x;p->my=e->motion.y;}if(p->motion)p->motion(p,p->mx,p->my);break;
 case SDL_EVENT_MOUSE_BUTTON_DOWN:case SDL_EVENT_MOUSE_BUTTON_UP:if(p->button)p->button(p,mouse(e->button.button),e->type==SDL_EVENT_MOUSE_BUTTON_DOWN,mods(SDL_GetModState()));break;
 case SDL_EVENT_MOUSE_WHEEL:if(p->scroll){double d=e->wheel.direction==SDL_MOUSEWHEEL_FLIPPED?-1:1;p->scroll(p,e->wheel.x*d,e->wheel.y*d);}break;
 }}
/* ABI: 64-byte records, native-endian. Java owns and reuses the direct buffer.
   Never drop an event when full; leave it in SDL until the next chunk. */
#include <stdint.h>
typedef struct BatchRecord {uint64_t window,callback;int32_t type,a,b,c,d,pad;double x,y;uint64_t reserved;} BatchRecord;
_Static_assert(sizeof(BatchRecord)==64,"Batch ABI size");
GLFWAPI int glfwSDLBatchVersion(void){return 1;}
GLFWAPI void glfwSDLBatchRegister(GLFWwindow*p,int type,void*callback){if(type>=0&&type<4)p->batch_expected[type]=callback;}
static bool batch_record(SDL_Event*e,BatchRecord*r){
    SDL_Window*s=SDL_GetWindowFromEvent(e);if(!s)return false;
    GLFWwindow*p=SDL_GetPointerProperty(SDL_GetWindowProperties(s),"sdlbackport.window",NULL);if(!p)return false;
    int type;void*callback;
    switch(e->type){
    case SDL_EVENT_KEY_DOWN:case SDL_EVENT_KEY_UP:type=0;callback=(void*)p->key;break;
    case SDL_EVENT_MOUSE_MOTION:type=1;callback=(void*)p->motion;break;
    case SDL_EVENT_MOUSE_BUTTON_DOWN:case SDL_EVENT_MOUSE_BUTTON_UP:type=2;callback=(void*)p->button;break;
    case SDL_EVENT_MOUSE_WHEEL:type=3;callback=(void*)p->scroll;break;
    default:return false;
    }
    if(!callback||p->batch_expected[type]!=callback)return false;
    SDL_memset(r,0,sizeof(*r));r->window=(uintptr_t)p;r->callback=(uintptr_t)callback;r->type=type;r->reserved=SDL_GetWindowID(p->s);
    switch(type){
    case 0:r->a=keymap(e->key.scancode);r->b=e->key.scancode;r->c=e->type==SDL_EVENT_KEY_UP?0:e->key.repeat?2:1;r->d=mods(e->key.mod);break;
    case 1:SDL_memcpy(&r->b,&e->motion.x,sizeof(float));SDL_memcpy(&r->c,&e->motion.y,sizeof(float));r->a=p->cursor;r->x=e->motion.xrel;r->y=e->motion.yrel;break;
    case 2:r->a=mouse(e->button.button);r->b=e->type==SDL_EVENT_MOUSE_BUTTON_DOWN;r->c=mods(SDL_GetModState());break;
    case 3:{double direction=e->wheel.direction==SDL_MOUSEWHEEL_FLIPPED?-1:1;r->x=e->wheel.x*direction;r->y=e->wheel.y*direction;break;}
    }
    return true;
}
/* Per-record downcall preserves current-window/callback validity and commits
   cursor state at the correct time. Owned callbacks still execute in Java. */
GLFWAPI int glfwSDLBatchPrepare(BatchRecord*r){
    GLFWwindow*p=windows;while(p&&(uintptr_t)p!=r->window)p=p->next;if(!p||SDL_GetWindowID(p->s)!=r->reserved)return 0;
    void*cb=NULL;
    switch(r->type){case 0:cb=(void*)p->key;break;case 1:cb=(void*)p->motion;break;case 2:cb=(void*)p->button;break;case 3:cb=(void*)p->scroll;break;default:return 0;}
    if(r->type==1){if(p->cursor==GLFW_CURSOR_DISABLED){p->mx+=r->x;p->my+=r->y;}else{float x,y;SDL_memcpy(&x,&r->b,sizeof(float));SDL_memcpy(&y,&r->c,sizeof(float));p->mx=x;p->my=y;}r->x=p->mx;r->y=p->my;}
    if(cb&&(uintptr_t)cb==r->callback&&p->batch_expected[r->type]==cb)return 1;
    /* A mod replaced the callback during this chunk: deliver to its new owner. */
    if(cb)switch(r->type){
        case 0:p->key(p,r->a,r->b,r->c,r->d);break;
        case 1:p->motion(p,r->x,r->y);break;
        case 2:p->button(p,r->a,r->b,r->c);break;
        case 3:p->scroll(p,r->x,r->y);break;
    }
    return 0;
}
GLFWAPI int glfwSDLBatchPoll(BatchRecord*records,int capacity){
    if(!records||capacity<=0)return -1;
    if(!batch_active){SDL_PumpEvents();batch_active=true;batch_budget=BATCH_PASS_LIMIT;}
    if(batch_budget==0){batch_active=false;return -1;}
    if(capacity>BATCH_CHUNK_LIMIT)capacity=BATCH_CHUNK_LIMIT;
    if(capacity>batch_budget)capacity=batch_budget;
    SDL_Event events[BATCH_CHUNK_LIMIT];
    /* Peek first so compatibility events (including borrowed text/drop strings)
       remain in SDL until earlier managed records have reached Java. All event
       consumers must run on SDL's event thread; producers may append freely. */
    int ready=SDL_PeepEvents(events,capacity,SDL_PEEKEVENT,SDL_EVENT_FIRST,SDL_EVENT_LAST);
    if(ready<=0){batch_active=false;if(ready<0)platform_error();return -1;}
    int count=0;
    while(count<ready && batch_record(&events[count],&records[count]))count++;
    int take=count?count:1;
    int removed=SDL_PeepEvents(events,take,SDL_GETEVENT,SDL_EVENT_FIRST,SDL_EVENT_LAST);
    if(removed!=take){batch_active=false;SDL_SetError("Concurrent SDL event consumer interfered with batch polling");platform_error();return -1;}
    batch_budget-=take;
    if(!count){dispatch(&events[0]);return 0;}
    return count;
}
GLFWAPI void glfwPollEvents(void){batch_active=false;SDL_Event e;while(SDL_PollEvent(&e))dispatch(&e);}
GLFWAPI void glfwWaitEventsTimeout(double t){SDL_Event e;if(SDL_WaitEventTimeout(&e,(int)(t*1000)))dispatch(&e);glfwPollEvents();}
GLFWAPI int glfwGetKey(GLFWwindow*p,int k){int sc=glfwGetKeyScancode(k);return sc<0?GLFW_RELEASE:SDL_GetKeyboardState(NULL)[sc];}
GLFWAPI int glfwGetKeyScancode(int k){return k>=0&&k<=GLFW_KEY_LAST?reverse_keys[k]:-1;}
GLFWAPI const char*glfwGetKeyName(int k,int s){if(k!=-1)s=glfwGetKeyScancode(k);return s<0||s>=SDL_SCANCODE_COUNT?NULL:SDL_GetKeyName(SDL_GetKeyFromScancode(s,0,false));}
GLFWAPI void glfwGetCursorPos(GLFWwindow*p,double*x,double*y){if(x)*x=p->mx;if(y)*y=p->my;}
GLFWAPI void glfwSetCursorPos(GLFWwindow*p,double x,double y){p->mx=x;p->my=y;if(p->cursor!=GLFW_CURSOR_DISABLED)SDL_WarpMouseInWindow(p->s,x,y);}
GLFWAPI void glfwSetInputMode(GLFWwindow*p,int m,int v){if(m==GLFW_CURSOR){p->cursor=v;SDL_SetWindowRelativeMouseMode(p->s,v==GLFW_CURSOR_DISABLED);if(v==GLFW_CURSOR_NORMAL)SDL_ShowCursor();else SDL_HideCursor();}}
GLFWAPI int glfwGetInputMode(GLFWwindow*p,int m){return m==GLFW_CURSOR?p->cursor:0;}
GLFWAPI int glfwRawMouseMotionSupported(void){return 1;}
GLFWAPI void glfwSetClipboardString(GLFWwindow*p,const char*t){SDL_SetClipboardText(t);}
GLFWAPI const char*glfwGetClipboardString(GLFWwindow*p){static char*t;SDL_free(t);t=SDL_GetClipboardText();return t;}
GLFWAPI double glfwGetTime(void){return SDL_GetTicksNS()/1e9+time_offset;}
GLFWAPI uint64_t glfwGetTimerValue(void){return SDL_GetPerformanceCounter();}
GLFWAPI uint64_t glfwGetTimerFrequency(void){return SDL_GetPerformanceFrequency();}
GLFWAPI GLFWmonitor**glfwGetMonitors(int*n){static GLFWmonitor**ms;int c;SDL_DisplayID*ids=SDL_GetDisplays(&c);free(ms);ms=calloc(c,sizeof(*ms));for(int i=0;i<c;i++)ms[i]=(GLFWmonitor*)(uintptr_t)ids[i];SDL_free(ids);if(n)*n=c;return ms;}
GLFWAPI GLFWmonitor*glfwGetPrimaryMonitor(void){return (GLFWmonitor*)(uintptr_t)SDL_GetPrimaryDisplay();}
GLFWAPI const char*glfwGetMonitorName(GLFWmonitor*m){return SDL_GetDisplayName((SDL_DisplayID)(uintptr_t)m);}
GLFWAPI void glfwGetMonitorPos(GLFWmonitor*m,int*x,int*y){SDL_Rect r={0};SDL_GetDisplayBounds((SDL_DisplayID)(uintptr_t)m,&r);if(x)*x=r.x;if(y)*y=r.y;}
GLFWAPI const GLFWvidmode*glfwGetVideoMode(GLFWmonitor*m){static GLFWvidmode v;const SDL_DisplayMode*d=SDL_GetCurrentDisplayMode((SDL_DisplayID)(uintptr_t)m);if(!d)return NULL;v=(GLFWvidmode){d->w,d->h,8,8,8,(int)d->refresh_rate};return &v;}
GLFWAPI const GLFWvidmode*glfwGetVideoModes(GLFWmonitor*m,int*n){static GLFWvidmode*v;int c=0;SDL_DisplayMode**ds=SDL_GetFullscreenDisplayModes((SDL_DisplayID)(uintptr_t)m,&c);free(v);v=calloc(c,sizeof(*v));for(int i=0;i<c;i++)v[i]=(GLFWvidmode){ds[i]->w,ds[i]->h,8,8,8,(int)ds[i]->refresh_rate};SDL_free(ds);*n=c;return v;}
GLFWAPI GLFWmonitorfun glfwSetMonitorCallback(GLFWmonitorfun cb){static GLFWmonitorfun prev;GLFWmonitorfun old=prev;prev=cb;return old;}
GLFWAPI GLFWmonitor*glfwGetWindowMonitor(GLFWwindow*p){return SDL_GetWindowFlags(p->s)&SDL_WINDOW_FULLSCREEN?(GLFWmonitor*)(uintptr_t)SDL_GetDisplayForWindow(p->s):NULL;}
static SDL_DisplayID fullscreen_display(SDL_DisplayID requested, SDL_DisplayID current_display,
                                        SDL_DisplayID primary, int policy, bool wayland) {
    if(policy==2 && primary) return primary;
    if((policy==1 || (policy==0 && wayland)) && current_display) return current_display;
    return requested;
}
GLFWAPI void glfwSDLConfigure(int adaptive, int policy) {
    configured = true;
    if (SDL_SetAtomicInt(&adaptive_vsync, !!adaptive) != !!adaptive) {
        SDL_AddAtomicInt(&settings_generation, 1);
    }
    if(policy>=0 && policy<=3) fullscreen_policy=policy;
}
GLFWAPI void glfwSetWindowMonitor(GLFWwindow*p,GLFWmonitor*m,int x,int y,int w,int h,int hz){
    const char*driver=SDL_GetCurrentVideoDriver();
    bool wayland=driver && !SDL_strcmp(driver,"wayland");
    if(m){
        SDL_DisplayID target=fullscreen_display((SDL_DisplayID)(uintptr_t)m,
            SDL_GetDisplayForWindow(p->s),SDL_GetPrimaryDisplay(),fullscreen_policy,wayland);
        SDL_DisplayMode mode;
        if(!SDL_GetClosestFullscreenDisplayMode(target,w,h,hz==GLFW_DONT_CARE?0:hz,true,&mode)) {
            const SDL_DisplayMode*desktop=SDL_GetDesktopDisplayMode(target);
            if(!desktop){platform_error();return;}
            mode=*desktop;
        }
        /* Pass the display in the mode; never guess Wayland global coordinates.
           Avoid leave/re-enter cycles when already fullscreen. */
        if(!SDL_SetWindowFullscreenMode(p->s,&mode) || !SDL_SetWindowFullscreen(p->s,true))platform_error();
    }else{
        if((SDL_GetWindowFlags(p->s)&SDL_WINDOW_FULLSCREEN) && !SDL_SetWindowFullscreen(p->s,false)){platform_error();return;}
        if(!wayland)SDL_SetWindowPosition(p->s,x,y);
        if(!SDL_SetWindowSize(p->s,w,h))platform_error();
    }
}
GLFWAPI void glfwSetWindowIcon(GLFWwindow*p,int n,const GLFWimage*i){if(n){SDL_Surface*s=SDL_CreateSurfaceFrom(i->width,i->height,SDL_PIXELFORMAT_RGBA32,i->pixels,i->width*4);if(s){SDL_SetWindowIcon(p->s,s);SDL_DestroySurface(s);}}}

CB(WindowIconify,iconify,GLFWwindowiconifyfun) CB(WindowMaximize,maximize,GLFWwindowmaximizefun)
CB(WindowRefresh,refresh,GLFWwindowrefreshfun) GLFWAPI GLFWwindowcontentscalefun glfwSetWindowContentScaleCallback(GLFWwindow*p,GLFWwindowcontentscalefun cb){GLFWwindowcontentscalefun old=p->scale;p->scale=cb;p->scale_valid=0;return old;}
CB(Drop,drop,GLFWdropfun) CB(CharMods,charmods,GLFWcharmodsfun)
GLFWAPI void glfwFocusWindow(GLFWwindow*p){SDL_RaiseWindow(p->s);}
GLFWAPI void glfwIconifyWindow(GLFWwindow*p){SDL_MinimizeWindow(p->s);}
GLFWAPI void glfwRestoreWindow(GLFWwindow*p){SDL_RestoreWindow(p->s);}
GLFWAPI void glfwMaximizeWindow(GLFWwindow*p){SDL_MaximizeWindow(p->s);}
GLFWAPI void glfwSetWindowSizeLimits(GLFWwindow*p,int a,int b,int c,int d){SDL_SetWindowMinimumSize(p->s,a<0?0:a,b<0?0:b);SDL_SetWindowMaximumSize(p->s,c<0?0:c,d<0?0:d);}
GLFWAPI int glfwGetMouseButton(GLFWwindow*p,int b){int s=b==0?1:b==1?3:b==2?2:b+1;return !!(SDL_GetMouseState(NULL,NULL)&SDL_BUTTON_MASK(s));}
GLFWAPI void glfwWaitEvents(void){SDL_Event e;if(SDL_WaitEvent(&e))dispatch(&e);glfwPollEvents();}
GLFWAPI void glfwPostEmptyEvent(void){SDL_Event e={0};e.type=SDL_EVENT_USER;SDL_PushEvent(&e);}
struct GLFWcursor {SDL_Cursor*s;};
GLFWAPI GLFWcursor*glfwCreateStandardCursor(int shape){SDL_SystemCursor s=SDL_SYSTEM_CURSOR_DEFAULT;switch(shape){case GLFW_IBEAM_CURSOR:s=SDL_SYSTEM_CURSOR_TEXT;break;case GLFW_CROSSHAIR_CURSOR:s=SDL_SYSTEM_CURSOR_CROSSHAIR;break;case GLFW_HAND_CURSOR:s=SDL_SYSTEM_CURSOR_POINTER;break;case GLFW_HRESIZE_CURSOR:s=SDL_SYSTEM_CURSOR_EW_RESIZE;break;case GLFW_VRESIZE_CURSOR:s=SDL_SYSTEM_CURSOR_NS_RESIZE;break;}SDL_Cursor*c=SDL_CreateSystemCursor(s);if(!c)return NULL;GLFWcursor*p=malloc(sizeof(*p));if(!p){SDL_DestroyCursor(c);return NULL;}p->s=c;return p;}
GLFWAPI void glfwDestroyCursor(GLFWcursor*p){if(p){SDL_DestroyCursor(p->s);free(p);}}
GLFWAPI void glfwSetCursor(GLFWwindow*w,GLFWcursor*p){SDL_SetCursor(p?p->s:SDL_GetDefaultCursor());}
/* Unsupported optional facilities fail explicitly instead of pretending success. */
static void unsupported(const char*name){last_error=GLFW_FEATURE_UNIMPLEMENTED;last_description=name;if(errorcb)errorcb(last_error,name);}
GLFWAPI void glfwInitAllocator(const GLFWallocator*a){if(a)unsupported("Custom allocators are not supported by SDL Backport");}
GLFWAPI int glfwGetPlatform(void){const char*s=SDL_GetCurrentVideoDriver();if(!s)return 0;if(!SDL_strcmp(s,"x11"))return GLFW_PLATFORM_X11;if(!SDL_strcmp(s,"wayland"))return GLFW_PLATFORM_WAYLAND;if(!SDL_strcmp(s,"windows"))return GLFW_PLATFORM_WIN32;if(!SDL_strcmp(s,"cocoa"))return GLFW_PLATFORM_COCOA;return GLFW_PLATFORM_NULL;}
GLFWAPI int glfwPlatformSupported(int p){for(int i=0;i<SDL_GetNumVideoDrivers();i++){const char*s=SDL_GetVideoDriver(i);if((p==GLFW_PLATFORM_X11&&!SDL_strcmp(s,"x11"))||(p==GLFW_PLATFORM_WAYLAND&&!SDL_strcmp(s,"wayland"))||(p==GLFW_PLATFORM_WIN32&&!SDL_strcmp(s,"windows"))||(p==GLFW_PLATFORM_COCOA&&!SDL_strcmp(s,"cocoa")))return 1;}return 0;}
GLFWAPI void glfwGetMonitorWorkarea(GLFWmonitor*m,int*x,int*y,int*w,int*h){SDL_Rect r={0};SDL_GetDisplayUsableBounds((SDL_DisplayID)(uintptr_t)m,&r);if(x)*x=r.x;if(y)*y=r.y;if(w)*w=r.w;if(h)*h=r.h;}
GLFWAPI void glfwGetMonitorPhysicalSize(GLFWmonitor*m,int*w,int*h){if(w)*w=0;if(h)*h=0;unsupported("Physical monitor size unavailable");}
GLFWAPI void glfwGetMonitorContentScale(GLFWmonitor*m,float*x,float*y){float s=SDL_GetDisplayContentScale((SDL_DisplayID)(uintptr_t)m);if(x)*x=s;if(y)*y=s;}
GLFWAPI void glfwSetMonitorUserPointer(GLFWmonitor*m,void*p){SDL_SetPointerProperty(SDL_GetDisplayProperties((SDL_DisplayID)(uintptr_t)m),"sdlbackport.user",p);}
GLFWAPI void*glfwGetMonitorUserPointer(GLFWmonitor*m){return SDL_GetPointerProperty(SDL_GetDisplayProperties((SDL_DisplayID)(uintptr_t)m),"sdlbackport.user",NULL);}
GLFWAPI void glfwSetGamma(GLFWmonitor*m,float g){unsupported("Gamma ramps unsupported");}
GLFWAPI const GLFWgammaramp*glfwGetGammaRamp(GLFWmonitor*m){unsupported("Gamma ramps unsupported");return NULL;}
GLFWAPI void glfwSetGammaRamp(GLFWmonitor*m,const GLFWgammaramp*r){unsupported("Gamma ramps unsupported");}
GLFWAPI void glfwWindowHintString(int hint, const char *value) {
    char **destination;
    switch (hint) {
        case GLFW_X11_CLASS_NAME: destination = &x11_class_hint; break;
        case GLFW_X11_INSTANCE_NAME: destination = &x11_instance_hint; break;
        case GLFW_WAYLAND_APP_ID: destination = &wayland_app_id_hint; break;
        case GLFW_COCOA_FRAME_NAME: destination = &cocoa_frame_hint; break;
        default:
            last_error = GLFW_INVALID_ENUM;
            SDL_snprintf(attribute_error, sizeof(attribute_error), "Invalid string window hint 0x%08X", (unsigned int)hint);
            last_description = attribute_error;
            if (errorcb) errorcb(last_error, last_description);
            return;
    }
    if (!value) {
        last_error = GLFW_INVALID_VALUE;
        last_description = "String window hint value must not be NULL";
        if (errorcb) errorcb(last_error, last_description);
        return;
    }
    char *copy = SDL_strdup(value);
    if (!copy) {
        last_error = GLFW_OUT_OF_MEMORY;
        last_description = "Cannot copy string window hint";
        if (errorcb) errorcb(last_error, last_description);
        return;
    }
    SDL_free(*destination);
    *destination = copy;
    /* SDL 3.2 has no public override for X11 res_name or Cocoa frame autosave.
       Retain these advisory hints without rejecting otherwise valid windows. */
}
GLFWAPI void glfwSetWindowAspectRatio(GLFWwindow*w,int n,int d){float r=n>0&&d>0?(float)n/d:0;SDL_SetWindowAspectRatio(w->s,r,r);}
GLFWAPI void glfwGetWindowFrameSize(GLFWwindow*w,int*l,int*t,int*r,int*b){int a=0,c=0,d=0,e=0;SDL_GetWindowBordersSize(w->s,&a,&c,&d,&e);if(l)*l=c;if(t)*t=a;if(r)*r=e;if(b)*b=d;}
GLFWAPI float glfwGetWindowOpacity(GLFWwindow*w){return SDL_GetWindowOpacity(w->s);}
GLFWAPI void glfwSetWindowOpacity(GLFWwindow*w,float f){SDL_SetWindowOpacity(w->s,f);}
GLFWAPI void glfwRequestWindowAttention(GLFWwindow*w){SDL_FlashWindow(w->s,SDL_FLASH_UNTIL_FOCUSED);}
GLFWAPI void glfwSetWindowAttrib(GLFWwindow *window, int attribute, int value) {
    bool enabled = value != GLFW_FALSE;
    switch (attribute) {
        case GLFW_AUTO_ICONIFY:
            window->auto_iconify = enabled;
            return;
        case GLFW_FOCUS_ON_SHOW:
            window->focus_on_show = enabled;
            return;
        case GLFW_RESIZABLE:
            if (!SDL_SetWindowResizable(window->s, enabled)) platform_error();
            return;
        case GLFW_DECORATED:
            if (!SDL_SetWindowBordered(window->s, enabled)) platform_error();
            return;
        case GLFW_FLOATING:
            if (!SDL_SetWindowAlwaysOnTop(window->s, enabled)) platform_error();
            return;
        default:
            SDL_snprintf(attribute_error, sizeof(attribute_error),
                "Window attribute 0x%08X unsupported (value %d)", (unsigned int)attribute, value);
            unsupported(attribute_error);
    }
}
GLFWAPI GLFWcursor*glfwCreateCursor(const GLFWimage*i,int x,int y){SDL_Surface*s=SDL_CreateSurfaceFrom(i->width,i->height,SDL_PIXELFORMAT_RGBA32,i->pixels,i->width*4);if(!s)return NULL;SDL_Cursor*c=SDL_CreateColorCursor(s,x,y);SDL_DestroySurface(s);if(!c)return NULL;GLFWcursor*p=malloc(sizeof(*p));if(!p){SDL_DestroyCursor(c);return NULL;}p->s=c;return p;}
/* No joystick devices are exposed by this video-only backend. */
GLFWAPI int glfwJoystickPresent(int j){return 0;}
GLFWAPI const float*glfwGetJoystickAxes(int j,int*n){if(n)*n=0;return NULL;}
GLFWAPI const unsigned char*glfwGetJoystickButtons(int j,int*n){if(n)*n=0;return NULL;}
GLFWAPI const unsigned char*glfwGetJoystickHats(int j,int*n){if(n)*n=0;return NULL;}
GLFWAPI const char*glfwGetJoystickName(int j){return NULL;}
GLFWAPI const char*glfwGetJoystickGUID(int j){return NULL;}
GLFWAPI void glfwSetJoystickUserPointer(int j,void*p){}
GLFWAPI void*glfwGetJoystickUserPointer(int j){return NULL;}
GLFWAPI int glfwJoystickIsGamepad(int j){return 0;}
GLFWAPI GLFWjoystickfun glfwSetJoystickCallback(GLFWjoystickfun cb){static GLFWjoystickfun old;GLFWjoystickfun p=old;old=cb;return p;}
GLFWAPI int glfwUpdateGamepadMappings(const char*s){return 0;}
GLFWAPI const char*glfwGetGamepadName(int j){return NULL;}
GLFWAPI int glfwGetGamepadState(int j,GLFWgamepadstate*s){return 0;}
GLFWAPI void glfwSetTime(double t){time_offset=t-SDL_GetTicksNS()/1e9;}

/* Read-only platform handles for integrations. Never transfer ownership to callers.
   Missing handles signal platform unavailability rather than fabricating values. */
static void* native_pointer(GLFWwindow*w,const char*property){
    void*p=SDL_GetPointerProperty(SDL_GetWindowProperties(w->s),property,NULL);
    if(!p){last_error=GLFW_PLATFORM_UNAVAILABLE;last_description="Native handle unavailable on active SDL driver";if(errorcb)errorcb(last_error,last_description);}
    return p;
}
GLFWAPI void*glfwGetWin32Window(GLFWwindow*w){return native_pointer(w,SDL_PROP_WINDOW_WIN32_HWND_POINTER);}
GLFWAPI void*glfwGetCocoaWindow(GLFWwindow*w){return native_pointer(w,SDL_PROP_WINDOW_COCOA_WINDOW_POINTER);}
#ifdef __APPLE__
extern void *ember_cocoa_content_view(void *native_window);
#endif
GLFWAPI void *glfwGetCocoaView(GLFWwindow *window) {
#ifdef __APPLE__
    void *native = glfwGetCocoaWindow(window);
    return native ? ember_cocoa_content_view(native) : NULL;
#else
    (void)window;
    unsupported("Cocoa views are available only on macOS");
    return NULL;
#endif
}
GLFWAPI void*glfwGetWaylandWindow(GLFWwindow*w){return native_pointer(w,SDL_PROP_WINDOW_WAYLAND_SURFACE_POINTER);}
GLFWAPI void*glfwGetWaylandDisplay(void){return SDL_GetPointerProperty(SDL_GetGlobalProperties(),SDL_PROP_GLOBAL_VIDEO_WAYLAND_WL_DISPLAY_POINTER,NULL);}
GLFWAPI void*glfwGetX11Display(void){return windows?SDL_GetPointerProperty(SDL_GetWindowProperties(windows->s),SDL_PROP_WINDOW_X11_DISPLAY_POINTER,NULL):NULL;}
GLFWAPI unsigned long glfwGetX11Window(GLFWwindow*w){return (unsigned long)SDL_GetNumberProperty(SDL_GetWindowProperties(w->s),SDL_PROP_WINDOW_X11_WINDOW_NUMBER,0);}
/* These optional native monitor IDs are not exposed by SDL 3.2. Return an
   explicit unsupported result, but provide the symbols LWJGL loads eagerly. */
GLFWAPI unsigned long glfwGetX11Adapter(GLFWmonitor*m){unsupported("Native X11 output IDs unavailable through SDL");return 0;}
GLFWAPI unsigned long glfwGetX11Monitor(GLFWmonitor*m){unsupported("Native X11 CRTC IDs unavailable through SDL");return 0;}
GLFWAPI void*glfwGetWaylandMonitor(GLFWmonitor*m){unsupported("Native Wayland output handle unavailable through SDL");return NULL;}
GLFWAPI const char*glfwGetWin32Adapter(GLFWmonitor*m){unsupported("Native Win32 adapter name unavailable through SDL");return NULL;}
GLFWAPI const char*glfwGetWin32Monitor(GLFWmonitor*m){unsupported("Native Win32 monitor name unavailable through SDL");return NULL;}
GLFWAPI unsigned int glfwGetCocoaMonitor(GLFWmonitor*m){unsupported("Native Cocoa display ID unavailable through SDL");return 0;}
GLFWAPI void glfwSetX11SelectionString(const char*s){if(!SDL_SetPrimarySelectionText(s))platform_error();}
GLFWAPI const char*glfwGetX11SelectionString(void){static char*text;SDL_free(text);text=SDL_GetPrimarySelectionText();return text;}
GLFWAPI GLFWwindow*glfwAttachWin32Window(void*handle,GLFWwindow*share){unsupported("Attaching externally owned Win32 windows is not supported");return NULL;}

#include "vulkan_unavailable.h"
