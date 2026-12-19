/* Includes backend to exercise event translation with deterministic SDL events. */
#define SDL_GL_SetSwapInterval test_swap_interval
#include "../glfw_sdl.c"
#undef SDL_GL_SetSwapInterval
static int swaps[4], swap_count, fail_all;
bool SDLCALL test_swap_interval(int interval){swaps[swap_count++]=interval;return !fail_all && interval!=-1;}
#include <stdio.h>
#define CHECK(x) do { if(!(x)){fprintf(stderr,"FAIL line %d: %s (%s)\n",__LINE__,#x,SDL_GetError());exit(1);} } while(0)
static int motions, buttons;
static double last_x;
static void motion(GLFWwindow*w,double x,double y){(void)w;(void)y;motions++;last_x=x;}
static void button(GLFWwindow*w,int b,int action,int modifiers){(void)w;(void)b;(void)action;(void)modifiers;CHECK(motions==4000);CHECK(last_x==1000.0);buttons++;}
static int other_thread(void*data){(void)data;CHECK(glfwGetCurrentContext()==NULL);return 0;}
static char callback_order[32];static int callback_count;
static void size_cb(GLFWwindow*w,int x,int y){callback_order[callback_count++]='s';}
static void fb_cb(GLFWwindow*w,int x,int y){callback_order[callback_count++]='f';}
static void scale_cb(GLFWwindow*w,float x,float y){callback_order[callback_count++]='d';}
int main(void){
 CHECK(fullscreen_display(1,2,3,0,true)==2);
 CHECK(fullscreen_display(1,2,3,0,false)==1);
 CHECK(fullscreen_display(1,2,3,1,false)==2);
 CHECK(fullscreen_display(1,2,3,2,true)==3);
 CHECK(fullscreen_display(1,2,3,3,true)==1);
 CHECK(fullscreen_display(1,0,3,1,true)==1);
 /* A controller or another SDL client may own these before GLFW starts. */
 CHECK(SDL_InitSubSystem(SDL_INIT_GAMEPAD | SDL_INIT_VIDEO));
 glfwTerminate();
 CHECK(SDL_WasInit(SDL_INIT_VIDEO) == SDL_INIT_VIDEO);
 CHECK(SDL_WasInit(SDL_INIT_GAMEPAD) == SDL_INIT_GAMEPAD);
 CHECK(glfwInit());
 CHECK(glfwInit());
 glfwTerminate();
 glfwTerminate();
 CHECK(SDL_WasInit(SDL_INIT_VIDEO) == SDL_INIT_VIDEO);
 CHECK(SDL_WasInit(SDL_INIT_GAMEPAD) == SDL_INIT_GAMEPAD);
 SDL_QuitSubSystem(SDL_INIT_VIDEO);
 CHECK(SDL_WasInit(SDL_INIT_VIDEO) == 0);
 SDL_QuitSubSystem(SDL_INIT_GAMEPAD);
 CHECK(glfwInit());
 glfwDefaultWindowHints();

 char class_name[] = "EmberTest";
 glfwWindowHintString(GLFW_X11_CLASS_NAME, class_name);
 class_name[0] = 'X';
 CHECK(SDL_strcmp(x11_class_hint, "EmberTest") == 0);
 glfwWindowHintString(GLFW_X11_INSTANCE_NAME, "minecraft");
 glfwWindowHintString(GLFW_WAYLAND_APP_ID, "dev.ember.test");
 glfwWindowHintString(GLFW_COCOA_FRAME_NAME, "Minecraft");
 CHECK(glfwGetError(NULL) == GLFW_NO_ERROR);
 glfwWindowHintString(GLFW_X11_CLASS_NAME, NULL);
 CHECK(glfwGetError(NULL) == GLFW_INVALID_VALUE);
 CHECK(SDL_strcmp(x11_class_hint, "EmberTest") == 0);
 glfwWindowHintString(0x12345678, "invalid");
 CHECK(glfwGetError(NULL) == GLFW_INVALID_ENUM);
 glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
 GLFWwindow *policy_window = glfwCreateWindow(64, 64, "attribute regression", NULL, NULL);
 CHECK(policy_window);
 CHECK(!SDL_strcmp(glfwGetWindowTitle(policy_window), "attribute regression"));
 glfwSetWindowTitle(policy_window, "new title");
 CHECK(!SDL_strcmp(glfwGetWindowTitle(policy_window), "new title"));
 glfwDestroyWindow(NULL);
 CHECK(glfwGetWindowAttrib(policy_window, GLFW_AUTO_ICONIFY) == GLFW_TRUE);
 CHECK(glfwGetWindowAttrib(policy_window, GLFW_FOCUS_ON_SHOW) == GLFW_TRUE);
 glfwSetWindowAttrib(policy_window, GLFW_AUTO_ICONIFY, GLFW_FALSE);
 glfwSetWindowAttrib(policy_window, GLFW_FOCUS_ON_SHOW, GLFW_FALSE);
 CHECK(glfwGetError(NULL) == GLFW_NO_ERROR);
 CHECK(glfwGetWindowAttrib(policy_window, GLFW_AUTO_ICONIFY) == GLFW_FALSE);
 CHECK(glfwGetWindowAttrib(policy_window, GLFW_FOCUS_ON_SHOW) == GLFW_FALSE);
 glfwWindowHint(GLFW_AUTO_ICONIFY, GLFW_FALSE);
 glfwWindowHint(GLFW_FOCUS_ON_SHOW, GLFW_FALSE);
 GLFWwindow *second_policy_window = glfwCreateWindow(64, 64, "second policy", NULL, NULL);
 CHECK(second_policy_window);
 glfwSetWindowAttrib(policy_window, GLFW_AUTO_ICONIFY, GLFW_TRUE);
 CHECK(glfwGetWindowAttrib(second_policy_window, GLFW_AUTO_ICONIFY) == GLFW_FALSE);
 CHECK(glfwGetWindowAttrib(second_policy_window, GLFW_FOCUS_ON_SHOW) == GLFW_FALSE);
 glfwSetWindowAttrib(policy_window, 0x12345678, GLFW_TRUE);
 const char *attribute_description;
 CHECK(glfwGetError(&attribute_description) == GLFW_FEATURE_UNIMPLEMENTED);
 CHECK(SDL_strstr(attribute_description, "0x12345678") != NULL);
 glfwDestroyWindow(second_policy_window);
 glfwDestroyWindow(policy_window);
 glfwDefaultWindowHints();
 CHECK(!x11_class_hint && !x11_instance_hint && !wayland_app_id_hint && !cocoa_frame_hint);

 glfwSDLConfigure(0,0);swap_count=0;glfwSwapInterval(0);CHECK(swap_count==1&&swaps[0]==0);
 glfwSDLConfigure(1,0);swap_count=0;glfwSwapInterval(1);CHECK(swap_count==2&&swaps[0]==-1&&swaps[1]==1);
 swap_count=0;glfwSwapInterval(0);CHECK(swap_count==1&&swaps[0]==0);
 fail_all=1;swap_count=0;
 SDL_SetError("swap failure fixture");
 glfwSwapInterval(1);
 SDL_SetError("unrelated later call");
 const char *description;
 CHECK(glfwGetError(&description)==GLFW_PLATFORM_ERROR);
 CHECK(SDL_strstr(description, "glfwSwapInterval: swap failure fixture") != NULL);
 CHECK(SDL_strstr(description, "SDL video active") != NULL);
 fail_all=0;glfwSDLConfigure(0,0);
 CHECK(SDL_GetHintBoolean(SDL_HINT_VIDEO_DOUBLE_BUFFER,false));
 CHECK(glfwGetKeyScancode(GLFW_KEY_A)==SDL_SCANCODE_A);
 for(int k=GLFW_KEY_KP_0;k<=GLFW_KEY_KP_EQUAL;k++)
    CHECK(keymap(glfwGetKeyScancode(k))==k);
 for(int k=GLFW_KEY_F1;k<=GLFW_KEY_F24;k++)
    CHECK(keymap(glfwGetKeyScancode(k))==k);
 CHECK(glfwGetKeyScancode(GLFW_KEY_MENU)==SDL_SCANCODE_APPLICATION);
 CHECK(glfwGetKeyScancode(GLFW_KEY_KP_0)==SDL_SCANCODE_KP_0);
 CHECK(glfwGetKeyName(GLFW_KEY_UNKNOWN,SDL_SCANCODE_COUNT)==NULL);
 CHECK(glfwGetKeyScancode(-1)==-1);
 CHECK(glfwGetKeyScancode(GLFW_KEY_LAST+1)==-1);
 GLFWwindow*w=glfwCreateWindow(320,240,"latency contract",NULL,NULL);CHECK(w);
 CHECK(glfwGetWindowAttrib(w,GLFW_RESIZABLE)==GLFW_TRUE);
 CHECK(glfwGetWindowAttrib(w,GLFW_DECORATED)==GLFW_TRUE);
 CHECK(glfwGetCurrentContext()==NULL);CHECK(SDL_GL_GetCurrentContext()==NULL);
 glfwMakeContextCurrent(w);CHECK(glfwGetCurrentContext()==w);
 glfwSDLSetPresentation(0, EMBER_IMMEDIATE);
 swap_count=0;glfwSwapInterval(1);
 CHECK(swap_count==1&&swaps[0]==0);
 CHECK(glfwSDLGetPresentation(1)==0 && glfwSDLGetPresentation(8)==1);
 glfwSDLSetPresentation(1, -10); CHECK(glfwSDLGetPresentation(4)==1);
 glfwSDLSetPresentation(1, 999); CHECK(glfwSDLGetPresentation(4)==50);
 glfwSDLSetPresentation(0, EMBER_GAME);
 glfwSwapBuffers(w);
 CHECK(swap_count==2&&swaps[1]==1);
 CHECK(glfwSDLGetPresentation(1)==1 && glfwSDLGetPresentation(8)==1);
 GLFWwindow*second=glfwCreateWindow(160,120,"shared",NULL,w);CHECK(second);
 CHECK(glfwGetCurrentContext()==w);CHECK(SDL_GL_GetCurrentContext()==w->ctx);
 SDL_Thread*t=SDL_CreateThread(other_thread,"context-isolation",NULL);CHECK(t);SDL_WaitThread(t,NULL);
 glfwPollEvents();
 glfwSetWindowSizeCallback(w,size_cb);glfwSetFramebufferSizeCallback(w,fb_cb);glfwSetWindowContentScaleCallback(w,scale_cb);
 notify_size(w,320,240,false);notify_size(w,320,240,false);
 notify_size(w,640,480,true);notify_size(w,640,480,true);
 notify_scale(w,1.25f);notify_scale(w,1.25f);
 notify_size(w,400,300,false);notify_size(w,320,240,false);
 notify_scale(w,1.5f);notify_scale(w,1.25f);
 CHECK(callback_count==7);CHECK(!SDL_memcmp(callback_order,"sfdssdd",7));
 glfwSetWindowSizeCallback(w,size_cb);notify_size(w,320,240,false);CHECK(callback_count==8);
 glfwSetWindowSizeCallback(w,NULL);glfwSetFramebufferSizeCallback(w,NULL);glfwSetWindowContentScaleCallback(w,NULL);
 glfwSetCursorPos(w,0,0);w->cursor=GLFW_CURSOR_DISABLED;
 glfwSetCursorPosCallback(w,motion);glfwSetMouseButtonCallback(w,button);
 /* 8 kHz-scale burst: preserve every delta and the intervening button order. */
 Uint64 start=SDL_GetPerformanceCounter();
 for(int i=0;i<8000;i++){
  if(i==4000){SDL_Event b={0};b.type=SDL_EVENT_MOUSE_BUTTON_DOWN;b.button.windowID=SDL_GetWindowID(w->s);b.button.button=SDL_BUTTON_LEFT;CHECK(SDL_PushEvent(&b));}
  SDL_Event e={0};e.type=SDL_EVENT_MOUSE_MOTION;e.motion.windowID=SDL_GetWindowID(w->s);e.motion.xrel=0.25f;CHECK(SDL_PushEvent(&e));
 }
 glfwPollEvents();CHECK(motions==8000);CHECK(buttons==1);CHECK(last_x==2000.0);
 printf("8001 queued events: %.3f ms (synthetic CPU-only measurement)\n",1000.0*(SDL_GetPerformanceCounter()-start)/SDL_GetPerformanceFrequency());
 glfwDestroyWindow(second);glfwDestroyWindow(w);glfwTerminate();
 /* Environment/user hint wins over the low-latency default on reinitialization. */
 SDL_SetHintWithPriority(SDL_HINT_VIDEO_DOUBLE_BUFFER,"0",SDL_HINT_OVERRIDE);
 CHECK(glfwInit());CHECK(!SDL_GetHintBoolean(SDL_HINT_VIDEO_DOUBLE_BUFFER,true));glfwTerminate();
 puts("PASS: context isolation/restoration, input order/deltas, hint override, lookup bounds");
 return 0;
}
