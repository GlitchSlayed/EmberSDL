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
 puts("PASS: fence completion, bounded timeout, wait failure and deletion");
}
