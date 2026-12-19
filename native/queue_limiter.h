#ifndef EMBER_QUEUE_LIMITER_H
#define EMBER_QUEUE_LIMITER_H
#include "presentation.h"
#ifndef EMBER_MOCK_GL
#include <SDL3/SDL_opengl.h>
#include <SDL3/SDL_opengl_glext.h>
#endif
/* One frame's rendering fence, waited after presentation. This does not bound
   compositor buffers or scanout. No GL state mutation and no glFinish. */
typedef struct EmberQueue {
    PFNGLFENCESYNCPROC fence;
    PFNGLCLIENTWAITSYNCPROC wait;
    PFNGLDELETESYNCPROC destroy;
    int loaded, failed;
} EmberQueue;
static inline int ember_wait_frame_for(EmberQueue*q, GLsync fence, int budget_ms) {
    int success=0;
    const int attempts=ember_wait_budget(budget_ms);
    for(int i=0;i<attempts;i++) {
        GLenum result=q->wait(fence,i==0?GL_SYNC_FLUSH_COMMANDS_BIT:0,1000000);
        if(result==GL_ALREADY_SIGNALED || result==GL_CONDITION_SATISFIED){success=1;break;}
        if(result!=GL_TIMEOUT_EXPIRED)break;
    }
    q->destroy(fence);
    if(!success)q->failed=1;
    return success;
}
static inline int ember_wait_frame(EmberQueue *q, GLsync fence) {
    return ember_wait_frame_for(q, fence, 50);
}
#endif
