precision mediump float;
uniform vec2 uSize;
void main(){
    vec2 uv=gl_FragCoord.xy/uSize;
    vec2 p=uv-0.5;
    p.x*=uSize.x/uSize.y;
    float light=1.0-smoothstep(0.0,0.8,length(p));
    float linen=0.5+0.25*sin(gl_FragCoord.x*0.52+gl_FragCoord.y*0.26)+0.25*cos(gl_FragCoord.y*0.7);
    vec3 col=mix(vec3(0.025,0.028,0.030),vec3(0.072,0.070,0.063),light);
    col+=linen*0.009;
    gl_FragColor=vec4(col,1.0);
}
