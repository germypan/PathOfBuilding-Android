attribute vec2 aPos;
attribute vec4 aInfo;
uniform vec2 uCenter;
uniform vec2 uScale;
uniform float uZoom;
uniform float uMaxPoint;
varying mediump vec4 vInfo;
varying mediump float vSize;
void main(){
    gl_Position=vec4((aPos-uCenter)*uScale,0.0,1.0);
    float k=aInfo.x;
    float base=1.0;
    if(k>0.5)base=1.48;
    if(k>1.5)base=1.85;
    if(k>3.5)base=2.40;
    if(k>4.5)base=2.90;
    vSize=clamp(base*uZoom,2.1,uMaxPoint);
    gl_PointSize=vSize;
    vInfo=aInfo;
}
