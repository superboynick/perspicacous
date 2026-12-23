#version 120
varying vec2 v_uv;
uniform sampler2D u_world;
uniform sampler2D u_noise;
uniform vec2 u_step;
uniform float u_time;
uniform float u_rush;
uniform vec2 u_flow;
uniform float u_cut;
uniform float u_pain;
uniform float u_demon;
uniform float u_ink;
uniform float u_motion;
uniform float u_style;

float line(vec4 p,vec4 q) {
    float gap=abs(p.a-q.a);
    float d=p.a<.2?.009:.015;
    float silhouette=smoothstep(d*.66,d*1.43,gap);
    float color=length(p.rgb-q.rgb);
    float internal=smoothstep(.35,.83,color)*.55;
    if(p.a>.99 && q.a>.99) return 0.;
    // Fade both sides of a distant edge identically so a mountain keeps
    // its cool rim without acquiring the same ink weight as the glove.
    return max(silhouette,internal)*(1.-.75*smoothstep(.69,.91,min(p.a,q.a)));
}
void main() {
    vec2 e=vec2(u_step.x,0.);
    vec2 n=vec2(0.,u_step.y);
    vec4 pixel=texture2D(u_world,v_uv);
    vec4 l=texture2D(u_world,v_uv-e);
    vec4 r=texture2D(u_world,v_uv+e);
    vec4 t=texture2D(u_world,v_uv+n);
    vec4 b=texture2D(u_world,v_uv-n);
    float edge=max(max(line(pixel,l),line(pixel,r)),max(line(pixel,t),line(pixel,b)));
    // The ghost's holes show the true depth of the world behind it. Treat
    // these depth jumps as a halftone, or ink will fill the entire figure.
    float nearest=min(pixel.a,min(min(l.a,r.a),min(t.a,b.a)));
    if (nearest<.028) edge*=.12;
    vec3 c=pixel.rgb;
    vec3 ink=mix(vec3(.039,.030,.080),vec3(.018,.030,.071),step(.5,u_style));
    c=mix(c,ink,clamp(edge*u_ink,0.,.96));
    float lum=dot(c,vec3(.30,.59,.11));
    c=mix(vec3(lum),c,1.105);
    vec2 center=v_uv-.5;
    float rad=length(center);
    float vignette=smoothstep(.27,.73,rad);
    c*=1.-vignette*.19;
    float dust=texture2D(u_noise,gl_FragCoord.xy/256.).r;
    c+=(dust-.5)*.039;
    if (u_style==3. && u_motion>.001) {
        // Stable angular lanes, each with an independent radial phase. Short
        // tapered scratches move outwards. The centre stays clear for aim.
        float speed=max(u_rush,u_cut*.86);
        if(speed>.03 && rad>.225){
            vec2 path=center-u_flow*speed;
            float lane=atan(path.y,path.x)*53.;
            float hash=texture2D(u_noise,vec2((floor(lane)+.5)/256.,.359375)).r;
            float wave=fract(u_time*(1.36+hash*1.8)+hash*23.);
            float end=.29+wave*.53-.05*speed;
            float tail=(end-length(path))/(.038+.21*hash*speed);
            float width=(.048+.15*speed)*(1.-smoothstep(.01,.96,tail));
            float stroke=(1.-smoothstep(width,width+.072,abs(fract(lane)-.5)))
                         *step(0.,tail)*step(tail,1.)*smoothstep(.23,.53,rad);
            float amount=u_motion*speed*stroke*smoothstep(.28,.57,hash);
            c=mix(c,mix(vec3(.81,.99,1.),vec3(1.,.57,.19),u_cut),amount*.93);
        }
        float beat=u_motion*u_cut*u_cut;
        c=mix(c,c*vec3(1.17,.89,.81),beat);
        c+=vec3(.17,.032,.014)*beat*vignette;
    } else if (u_rush>.04 && rad>.27) {
        float a=atan(center.y,center.x);
        float dart=texture2D(u_noise,vec2(floor(a*156.)/256.,floor(u_time*18.)/256.)).r;
        float strength=max(0.,dart-.82)*5.5*smoothstep(.31,.63,rad)*u_rush*u_motion;
        c=mix(c,vec3(1.,.97,.78),strength*.77);
    }
    c=mix(c,vec3(.93,.13,.044),u_demon*.38*vignette);
    c=mix(c,vec3(1.,.02,.074),u_pain*(.17+.68*vignette));
    gl_FragColor=vec4(c,1.);
}
