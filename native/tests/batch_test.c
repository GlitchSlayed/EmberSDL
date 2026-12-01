#define SDL_PollEvent counted_poll
#define SDL_PumpEvents counted_pump
#define SDL_PeepEvents counted_peep
#include "../glfw_sdl.c"
#undef SDL_PollEvent
#undef SDL_PumpEvents
#undef SDL_PeepEvents
extern bool SDLCALL SDL_PollEvent(SDL_Event*);
extern void SDLCALL SDL_PumpEvents(void);
extern int SDLCALL SDL_PeepEvents(SDL_Event*,int,SDL_EventAction,Uint32,Uint32);
static int pump_calls,poll_calls,peep_calls;
bool SDLCALL counted_poll(SDL_Event*e){poll_calls++;return SDL_PollEvent(e);}
void SDLCALL counted_pump(void){pump_calls++;SDL_PumpEvents();}
int SDLCALL counted_peep(SDL_Event*e,int n,SDL_EventAction a,Uint32 first,Uint32 last){peep_calls++;return SDL_PeepEvents(e,n,a,first,last);}
#include <stdio.h>
#define CHECK(x) do{if(!(x)){fprintf(stderr,"FAIL %s line %d\n",#x,__LINE__);exit(1);}}while(0)
static int legacy,delivered,barriers,chars;
static void char_cb(GLFWwindow*w,unsigned int ch){if(ch==65||ch==0x1f600)chars++;}
static void motion_cb(GLFWwindow*w,double x,double y){legacy++;}
static void focus_cb(GLFWwindow*w,int focused){CHECK(delivered==4000);barriers++;}
static void push_motion(GLFWwindow*w){SDL_Event e={0};e.type=SDL_EVENT_MOUSE_MOTION;e.motion.windowID=SDL_GetWindowID(w->s);e.motion.xrel=0.25f;CHECK(SDL_PushEvent(&e));}
int main(void){
 CHECK(glfwInit());GLFWwindow*w=glfwCreateWindow(320,240,"batch test",NULL,NULL);CHECK(w);glfwPollEvents();
 w->cursor=GLFW_CURSOR_DISABLED;w->mx=0;
 glfwSetCursorPosCallback(w,motion_cb);glfwSetWindowFocusCallback(w,focus_cb);
 glfwSDLBatchRegister(w,1,(void*)motion_cb);
 for(int i=0;i<8000;i++){
  if(i==4000){SDL_Event e={0};e.type=SDL_EVENT_WINDOW_FOCUS_GAINED;e.window.windowID=SDL_GetWindowID(w->s);CHECK(SDL_PushEvent(&e));}
  push_motion(w);
 }
 pump_calls=poll_calls=peep_calls=0;
 BatchRecord records[64];int count,polls=0;
 while((count=glfwSDLBatchPoll(records,64))>=0){
  polls++;for(int i=0;i<count;i++){
   CHECK(glfwSDLBatchPrepare(&records[i])==1);delivered++;
   CHECK(records[i].x==delivered*0.25);double x;glfwGetCursorPos(w,&x,NULL);CHECK(x==records[i].x);
  }
 }
 CHECK(delivered==8000&&legacy==0&&barriers==1&&polls<150);
 CHECK(pump_calls==1&&poll_calls==0&&peep_calls<260);
 printf("8001 events: %d SDL pump, %d bulk queue calls, %d individual polls\n",pump_calls,peep_calls,poll_calls);
 glfwSetCharCallback(w,char_cb);
 push_motion(w);
 SDL_Event text={0};text.type=SDL_EVENT_TEXT_INPUT;text.text.windowID=SDL_GetWindowID(w->s);text.text.text="A\xF0\x9F\x98\x80";CHECK(SDL_PushEvent(&text));
 push_motion(w);
 CHECK(glfwSDLBatchPoll(records,64)==1);CHECK(chars==0);CHECK(glfwSDLBatchPrepare(&records[0])==1);
 CHECK(glfwSDLBatchPoll(records,64)==0);CHECK(chars==2);
 CHECK(glfwSDLBatchPoll(records,64)==1);CHECK(glfwSDLBatchPrepare(&records[0])==1);CHECK(glfwSDLBatchPoll(records,64)==-1);
 // A large burst is bounded per polling pass, not discarded.
 for(int i=0;i<20000;i++)push_motion(w);
 int total=0;while((count=glfwSDLBatchPoll(records,64))>=0){for(int i=0;i<count;i++)CHECK(glfwSDLBatchPrepare(&records[i])==1);total+=count;}
 CHECK(total==BATCH_PASS_LIMIT);
 while((count=glfwSDLBatchPoll(records,64))>=0){for(int i=0;i<count;i++)CHECK(glfwSDLBatchPrepare(&records[i])==1);total+=count;}
 CHECK(total==20000);
 push_motion(w);push_motion(w);count=glfwSDLBatchPoll(records,64);CHECK(count==2);
 CHECK(glfwSDLBatchPrepare(&records[0])==1);
 glfwSetCursorPosCallback(w,motion_cb); // even reinstalling same pointer revokes ownership
 CHECK(glfwSDLBatchPrepare(&records[1])==0);CHECK(legacy==1);
 CHECK(glfwSDLBatchPoll(records,64)==-1);
 glfwSDLBatchRegister(w,1,(void*)motion_cb);push_motion(w);CHECK(glfwSDLBatchPoll(records,64)==1);
 glfwDestroyWindow(w);CHECK(glfwSDLBatchPrepare(&records[0])==0);
 glfwTerminate();puts("PASS 8000 ordered events, barrier, cursor queries, bounded chunks, zero managed upcalls, callback replacement and destruction");
}
