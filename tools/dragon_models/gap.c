// nearest-surface pass for finding holes. gcc -O3 -march=native -ffast-math -shared -fPIC gap.c -o gap.so -lm
#include <math.h>
#include <stdlib.h>
#include <string.h>
// q: n*4*5 floats: screen x,y (pixels), depth (bigger = nearer), u,v (texels). two[i]: 1 = sheet seen from both sides. side[i] sign given by winding on screen: front if area*sgn>0
void pass(const float*q,int n,const unsigned char*al,const unsigned char*core,int tw,int th,int W,int H,float*zb,int*id){
  for(int i=0;i<W*H;i++){zb[i]=-1e30f;id[i]=-1;}
  for(int f=0;f<n;f++)for(int k=0;k<2;k++){const float*A=q+f*20,*B=q+f*20+5*(k+1),*C=q+f*20+5*(k+2);
    double ax=A[0],ay=A[1],bx=B[0],by=B[1],cx=C[0],cy=C[1],D=(bx-ax)*(cy-ay)-(cx-ax)*(by-ay);if(fabs(D)<1e-9)continue;
    int x0=fmax(0,floor(fmin(ax,fmin(bx,cx))-.5)),x1=fmin(W-1,ceil(fmax(ax,fmax(bx,cx)))),y0=fmax(0,floor(fmin(ay,fmin(by,cy))-.5)),y1=fmin(H-1,ceil(fmax(ay,fmax(by,cy))));if(x0>x1||y0>y1)continue;
    double iD=1/D;
    for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){double px=x+.5-ax,py=y+.5-ay,b=(px*(cy-ay)-(cx-ax)*py)*iD,g=((bx-ax)*py-px*(by-ay))*iD,a=1-b-g;
      if(a<0||b<0||g<0)continue;float z=a*A[2]+b*B[2]+g*C[2];int p=y*W+x;if(z<=zb[p])continue;
      int u=floor(a*A[3]+b*B[3]+g*C[3]),v=floor(a*A[4]+b*B[4]+g*C[4]);if(u<0)u=0;if(v<0)v=0;if(u>=tw)u=tw-1;if(v>=th)v=th-1;if(al[v*tw+u]<128)continue;
      zb[p]=z;id[p]=f*2+(core[v*tw+u]?1:0);}}
}
// coloured picture with the same rules: tex rgba, shade per quad
void paint(const float*q,int n,const unsigned char*tex,int tw,int th,const float*sh,int W,int H,float*zb,unsigned char*img){
  for(int i=0;i<W*H;i++)zb[i]=-1e30f;
  for(int f=0;f<n;f++)for(int k=0;k<2;k++){const float*A=q+f*20,*B=q+f*20+5*(k+1),*C=q+f*20+5*(k+2);
    double ax=A[0],ay=A[1],bx=B[0],by=B[1],cx=C[0],cy=C[1],D=(bx-ax)*(cy-ay)-(cx-ax)*(by-ay);if(fabs(D)<1e-9)continue;
    int x0=fmax(0,floor(fmin(ax,fmin(bx,cx))-.5)),x1=fmin(W-1,ceil(fmax(ax,fmax(bx,cx)))),y0=fmax(0,floor(fmin(ay,fmin(by,cy))-.5)),y1=fmin(H-1,ceil(fmax(ay,fmax(by,cy))));if(x0>x1||y0>y1)continue;
    double iD=1/D;
    for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){double px=x+.5-ax,py=y+.5-ay,b=(px*(cy-ay)-(cx-ax)*py)*iD,g=((bx-ax)*py-px*(by-ay))*iD,a=1-b-g;
      if(a<0||b<0||g<0)continue;float z=a*A[2]+b*B[2]+g*C[2];int p=y*W+x;if(z<=zb[p])continue;
      int u=floor(a*A[3]+b*B[3]+g*C[3]),v=floor(a*A[4]+b*B[4]+g*C[4]);if(u<0)u=0;if(v<0)v=0;if(u>=tw)u=tw-1;if(v>=th)v=th-1;const unsigned char*t=tex+(v*tw+u)*4;if(t[3]<128)continue;
      zb[p]=z;const float*s=sh+f*3;for(int e=0;e<3;e++){float c=t[e]*s[e];img[p*3+e]=c>255?255:c;}}}
}
