attribute vec2 aPos;
attribute vec3 aColor;
uniform vec2 uCenter;
uniform vec2 uScale;
varying mediump vec3 vColor;
void main(){gl_Position=vec4((aPos-uCenter)*uScale,0.0,1.0);vColor=aColor;}
