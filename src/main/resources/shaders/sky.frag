#version 120
varying vec2 v_uv;
uniform vec3 u_forward;
uniform vec3 u_right;
uniform vec3 u_up;
uniform vec3 u_top;
uniform vec3 u_horizon;
uniform vec3 u_disc;
uniform vec3 u_sun;
uniform float u_time;
uniform float u_radius;
uniform float u_stage;
uniform float u_style;
uniform sampler2D u_noise;

float inkRing(float d,float r,float w) {
    return 1.-smoothstep(w,w+.0016,abs(d-r));
}
float paperNoise(vec2 uv) { return texture2D(u_noise,uv).r; }

// Three octaves quantized into two flat shapes. The coordinates are projected
// onto the sky in world space, so the silhouette never follows the camera.
float streaks(vec2 p) {
    vec2 q=p*vec2(.0044,.025);
    q.y+=.00032*floor(p.x*12.);
    float v=paperNoise(q)*.62+paperNoise(q*2.4)*.28+paperNoise(q*6.)*.10;
    return step(.637,v)*.4 + step(.74,v)*.45;
}

vec3 nightSky(vec3 sky,vec3 ray) {
    vec2 xy=ray.xz/(.18+max(0.,ray.y));
    vec2 star=xy*51.;
    float k=paperNoise((floor(star)+.5)/256.);
    if(k>.987) {
        float r=length(fract(star)-.5);
        float mag=.072+.054*sin(u_time*1.9+k*2220.);
        sky+=vec3(.76,.84,.95)*smoothstep(.055,.54,ray.y)*(1.-smoothstep(.02,mag+.04,r));
    }
    return sky;
}

void main() {
    vec2 screen=v_uv*2.-1.;
    vec3 ray=normalize(u_forward+u_right*screen.x+u_up*screen.y);
    float h=clamp(ray.y,0.,1.);
    bool snow=u_style==1.;
    bool harbor=u_style==2.;
    bool market=u_style==0. && u_stage==2.;
    bool eclipse=u_style==0. && u_stage==5.;
    bool polar=snow && u_stage==4.;
    vec3 sky=mix(u_horizon,u_top,smoothstep(.01,harbor?.63:.74,h));
    if (market||eclipse||polar) sky=nightSky(sky,ray);
    if(polar) {
        float az=atan(ray.z,ray.x);
        float y0=.32+.047*sin(5.*az+u_time*.24)+.04*sin(2.*az-u_time*.13);
        float t=h-y0;
        float ribbon=smoothstep(-.023,.039,t)*(1.-smoothstep(.045,.32,t));
        ribbon*=.76+.23*sin(az*7.+u_time*.19)+.16*sin(az*73.);
        sky=mix(sky,mix(vec3(.07,.98,.87),vec3(.28,.55,1.),smoothstep(.025,.17,t)),.55*ribbon);
    }
    float dist=length(ray-u_sun);
    float radius=u_radius;
    sky+=vec3(.12,.087,.048)*max(0.,1.-dist*1.85);
    if (eclipse) {
        vec3 d=ray-u_sun;
        float a=atan(d.y,d.x);
        float corona=.65+.24*sin(a*25.+u_time*.68)+.11*cos(a*63.-u_time*.34);
        sky+=vec3(1.,.34,.095)*exp(-abs(dist-radius)*(13.+14.*corona));
        sky+=vec3(1.,.52,.13)*inkRing(dist,radius+.004,.0019);
        sky+=vec3(.97,.21,.04)*inkRing(dist,radius+.024,.0003)*.56;
    } else if(snow) {
        sky+=vec3(.61,.66,.72)*inkRing(dist,radius+.02,.0012)*.39;
    } else if(!market) {
        sky+=vec3(.98,.81,.57)*inkRing(dist,radius+.024,.0008)*.38;
    }
    sky=mix(sky,u_disc,1.-smoothstep(radius-.001,radius+.001,dist));
    if(market){
        float cut=length(ray-normalize(u_sun+vec3(-.054,.032,.012)));
        vec3 moon=mix(u_horizon,u_top,smoothstep(.01,.74,h));
        sky=mix(sky,moon*.89,(1.-smoothstep(radius-.001,radius+.001,cut))*
                    (1.-smoothstep(radius-.001,radius+.001,dist)));
    }
    // Broken angular cloud streaks, kept clear of the lower skyline.
    vec2 p=ray.xz/max(.065,h+.025);
    p+=vec2(u_time*(harbor?.038:.013)+u_stage*.73,u_stage*.6);
    if (harbor) {
        vec2 q=p*.036;
        float v=paperNoise(q*.29)*.65+paperNoise(q*.49)*.24+paperNoise(q*1.43)*.11;
        float cloud=.6*step(.654,v)+.25*step(.721,v);
        sky=mix(sky,mix(vec3(1.,.96,.86),vec3(.98,1.,1.),step(.73,v)),cloud*smoothstep(.08,.36,h));
        sky+=vec3(.17,.19,.21)*streaks(p*2.04)*smoothstep(.16,.3,h);
    } else {
        if(snow) p.y+=p.x*.13;
        float cloud=streaks(p)*smoothstep(.057,.27,h);
        vec3 paint=mix(u_horizon,vec3(1.,.98,.94),snow?.88:.54);
        if(market||polar||eclipse) {paint=mix(u_top,u_horizon,.49); cloud*=.48;}
        if(eclipse)cloud*=smoothstep(radius,radius+.04,dist);
        sky=mix(sky,paint,cloud*(snow?.91:.74));
    }
    gl_FragColor=vec4(sky,1.);
}
