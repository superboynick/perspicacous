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
uniform float u_eclipse;
uniform float u_style;
uniform sampler2D u_noise;

void main() {
    vec2 screen=v_uv*2.-1.;
    vec3 ray=normalize(u_forward+u_right*screen.x+u_up*screen.y);
    float h=clamp(ray.y,0.,1.);
    vec3 sky=mix(u_horizon,u_top,smoothstep(.02,.78,h));
    float dist=length(ray-u_sun);
    float radius=u_style==0.? .161 : .098;
    sky+=vec3(.12,.087,.048)*max(0.,1.-dist*1.85);
    if (u_eclipse>.5) sky+=vec3(.84,.28,.08)*exp(-abs(dist-radius)*30.);
    sky=mix(sky,u_disc,1.-smoothstep(radius-.001,radius+.001,dist));
    // Broken angular cloud streaks, kept clear of the lower skyline.
    vec2 p=ray.xz/max(.065,h+.025);
    p.x+=u_time*.012;
    vec2 q=p*vec2(.003,.027);
    q.y+=.00042*floor(p.x*12.);
    float value=texture2D(u_noise,q).r*.58+texture2D(u_noise,q*2.6).r*.29
               +texture2D(u_noise,q*6.).r*.13;
    float cloud=(step(.67,value)*.32+step(.748,value)*.47)*smoothstep(.065,.24,h);
    vec3 ink=mix(u_horizon,vec3(1.,.95,.88),.39);
    sky=mix(sky,ink,cloud);
    gl_FragColor=vec4(sky,1.);
}
