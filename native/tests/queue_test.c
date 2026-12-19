#ifdef EMBER_MOCK_GL
// Only the wait/delete state machine runs in the dependency-free test.
#define APIENTRY
typedef unsigned int GLenum, GLbitfield;
typedef unsigned long long GLuint64;
typedef void *GLsync;
typedef GLsync (*PFNGLFENCESYNCPROC)(GLenum, GLbitfield);
typedef GLenum (*PFNGLCLIENTWAITSYNCPROC)(GLsync, GLbitfield, GLuint64);
typedef void (*PFNGLDELETESYNCPROC)(GLsync);
enum { GL_SYNC_FLUSH_COMMANDS_BIT=1, GL_ALREADY_SIGNALED=2, GL_CONDITION_SATISFIED,
       GL_TIMEOUT_EXPIRED, GL_WAIT_FAILED };
#endif
#include "../queue_limiter.h"
#include <stdio.h>
#include <stdlib.h>
#define CHECK(x) do{if(!(x)){fprintf(stderr,"FAIL: %s line %d\n",#x,__LINE__);exit(1);}}while(0)
static int calls,deletes,mode;
static GLenum APIENTRY wait_mock(GLsync s,GLbitfield flags,GLuint64 timeout){
 CHECK(s==(GLsync)1);CHECK(flags==(calls==0?GL_SYNC_FLUSH_COMMANDS_BIT:0));CHECK(timeout==1000000);calls++;
 if(mode==1)return GL_WAIT_FAILED;
 if(mode==2 || calls<3)return GL_TIMEOUT_EXPIRED;
 return GL_CONDITION_SATISFIED;
}
static void APIENTRY delete_mock(GLsync s){CHECK(s==(GLsync)1);deletes++;}
int main(void){
 EmberQueue q={0};q.wait=wait_mock;q.destroy=delete_mock;
 CHECK(ember_wait_frame(&q,(GLsync)1));CHECK(calls==3&&deletes==1&&!q.failed);
 calls=deletes=0;mode=1;CHECK(!ember_wait_frame(&q,(GLsync)1));CHECK(calls==1&&deletes==1&&q.failed);
 calls=deletes=0;q.failed=0;mode=2;CHECK(!ember_wait_frame(&q,(GLsync)1));CHECK(calls==50&&deletes==1&&q.failed);
 calls=deletes=0;q.failed=0;CHECK(!ember_wait_frame_for(&q,(GLsync)1,3));CHECK(calls==3&&deletes==1&&q.failed);
 calls=deletes=0;q.failed=0;CHECK(!ember_wait_frame_for(&q,(GLsync)1,0));CHECK(calls==1&&deletes==1&&q.failed);
 puts("PASS: fence completion, bounded timeout, wait failure and deletion");
}
