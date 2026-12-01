#ifndef EMBER_QUEUE_LIMITER_H
#define EMBER_QUEUE_LIMITER_H
#include <SDL3/SDL_opengl.h>
#include <SDL3/SDL_opengl_glext.h>
/* One frame's rendering fence, waited after presentation. This does not bound
   compositor buffers or scanout. No GL state mutation and no glFinish. */
typedef struct EmberQueue {
    PFNGLFENCESYNCPROC fence;
    PFNGLCLIENTWAITSYNCPROC wait;
    PFNGLDELETESYNCPROC destroy;
    int loaded, failed;
} EmberQueue;
static int ember_wait_frame(EmberQueue*q, GLsync fence) {
    int success=0;
    for(int i=0;i<50;i++) {
        GLenum result=q->wait(fence,i==0?GL_SYNC_FLUSH_COMMANDS_BIT:0,1000000);
        if(result==GL_ALREADY_SIGNALED || result==GL_CONDITION_SATISFIED){success=1;break;}
        if(result!=GL_TIMEOUT_EXPIRED)break;
    }
    q->destroy(fence);
    if(!success)q->failed=1;
    return success;
}
#endif
