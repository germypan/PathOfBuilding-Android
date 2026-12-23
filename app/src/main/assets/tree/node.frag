precision mediump float;
varying mediump vec4 vInfo;
varying mediump float vSize;
float ring(float r,float radius,float width){
    return 1.0-smoothstep(width,width+0.045,abs(r-radius));
}
float seg(vec2 p,vec2 a,vec2 b){
    vec2 v=b-a;
    return length(p-a-v*clamp(dot(p-a,v)/dot(v,v),0.0,1.0));
}
float stroke(float d){return 1.0-smoothstep(0.055,0.105,d);}
void main(){
    vec2 p=(gl_PointCoord-0.5)*2.0;
    float r=length(p);
    float k=vInfo.x, state=vInfo.y, g=vInfo.z, asc=vInfo.w;
    float shape=r;
    // Notables: bevelled hexagonal medallion. Keystone: diamond. Jewel: octagonal.
    if(k>0.5 && k<1.5)shape=max(abs(p.y),abs(p.x)*0.866+abs(p.y)*0.50);
    if(k>1.5 && k<2.5)shape=(abs(p.x)+abs(p.y))*0.85;
    if(k>2.5 && k<3.5)shape=max(max(abs(p.x),abs(p.y)),(abs(p.x)+abs(p.y))*0.72);
    if(shape>0.965)discard;
    vec3 rim=vec3(0.40,0.35,0.27);
    vec3 ink=vec3(0.67,0.59,0.43);
    if(asc>0.5){rim=vec3(0.43,0.34,0.51);ink=vec3(0.73,0.62,0.84);}
    if(state>0.5){rim=vec3(0.37,0.66,0.61);ink=vec3(0.56,0.84,0.76);}
    if(state>1.5){rim=vec3(0.88,0.65,0.32);ink=vec3(1.0,0.84,0.51);}
    if(vSize<8.0){gl_FragColor=vec4(mix(rim,ink,1.0-smoothstep(0.0,0.7,shape)),1.0);return;}
    float bevel=clamp(0.66-p.y*0.35-p.x*0.18,0.10,1.0);
    vec3 face=mix(vec3(0.045,0.053,0.056),rim*0.43,0.31+0.16*(1.0-r));
    vec3 col=mix(face,rim*bevel,ring(shape,0.83,0.092));
    col=mix(col,rim*0.74,ring(shape,0.66,0.024)*0.8);
    if(k>3.5){
        col=mix(col,rim,ring(r,0.52,0.040)*0.55);
        float compass=min(abs(p.x),abs(p.y));
        col=mix(col,ink,stroke(compass)*smoothstep(0.65,0.76,r)*(1.0-smoothstep(0.88,0.96,r)));
    }
    vec2 q=p*1.12;
    float mark=0.0;
    if(k>2.5 && k<3.5){ // jewel socket, hollow crystal
        mark=ring(abs(q.x)+abs(q.y),0.46,0.04);
        col=mix(col,vec3(0.015,0.020,0.022),1.0-smoothstep(0.26,0.38,abs(q.x)+abs(q.y)));
    }else if(g>0.5 && g<1.5){ // attack: crossed blades
        mark=max(stroke(seg(q,vec2(-.37,-.37),vec2(.37,.37))),stroke(seg(q,vec2(.37,-.37),vec2(-.37,.37))));
        mark=max(mark,stroke(seg(q,vec2(-.4,.15),vec2(-.15,.4))));
    }else if(g>1.5 && g<2.5){ // defence: angular shield
        vec2 a=vec2(-.35,-.3),b=vec2(.35,-.3),c=vec2(.28,.11),d=vec2(0.,.39),e=vec2(-.28,.11);
        mark=stroke(min(min(seg(q,a,b),seg(q,b,c)),min(seg(q,c,d),min(seg(q,d,e),seg(q,e,a)))));
    }else if(g>2.5 && g<3.5){ // elemental: forked spark
        mark=stroke(min(seg(q,vec2(.1,-.40),vec2(-.22,.04)),seg(q,vec2(-.22,.04),vec2(.22,-.04))));
        mark=max(mark,stroke(seg(q,vec2(.22,-.04),vec2(-.10,.4))));
    }else if(g>3.5 && g<4.5){ // health: plus
        mark=stroke(min(seg(q,vec2(-.35,0.),vec2(.35,0.)),seg(q,vec2(0.,-.35),vec2(0.,.35))));
    }else if(g>4.5 && g<5.5){ // attributes: three vertices
        mark=stroke(min(seg(q,vec2(0.,-.41),vec2(-.38,.29)),min(seg(q,vec2(-.38,.29),vec2(.38,.29)),seg(q,vec2(.38,.29),vec2(0.,-.41)))));
    }else{ // neutral: own geometric sigil
        mark=ring(abs(q.x)+abs(q.y),0.41,0.035);
        mark=max(mark,1.0-smoothstep(0.08,0.14,length(q)));
    }
    col=mix(col,ink,mark*0.91);
    if(state>1.5)col+=vec3(.11,.055,.014)*(1.0-smoothstep(0.25,0.85,r));
    gl_FragColor=vec4(col,1.0);
}
