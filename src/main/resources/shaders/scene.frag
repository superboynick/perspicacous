#version 120
varying vec4 v_shadow;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec3 v_color;
varying vec2 v_ink;
uniform sampler2D u_noise;
uniform sampler2D u_vault;
uniform vec2 u_vaultScale;
uniform float u_clock;
uniform sampler2D u_depth;
uniform mat4 u_camera;
uniform vec3 u_eye;
uniform vec3 u_sun;
uniform vec3 u_shade;
uniform vec3 u_fog;
uniform float u_hand;
uniform float u_weather;
uniform float u_range;
uniform float u_flash;
uniform float u_shadowStep;
uniform float u_style;

float grain(vec2 uv) { return texture2D(u_noise,uv).r; }
float depthAt(vec2 uv) { return dot(texture2D(u_depth,uv).rg,vec2(1.0,1.0/255.0)); }
float shadow(vec3 p,float bias) {
    vec3 s = 0.5*p+0.5;
    if (s.x<=0.0||s.y<=0.0||s.x>=1.0||s.y>=1.0||s.z>1.) return 1.0;
    float d=s.z-bias;
    vec2 e=vec2(u_shadowStep*.56,0.);
    float value=step(d,depthAt(s.xy+e.xy))+step(d,depthAt(s.xy-e.xy))+
                step(d,depthAt(s.xy+e.yx))+step(d,depthAt(s.xy-e.yx));
    return smoothstep(.13,.87,value*.25);
}

void main() {
    vec3 ray = u_eye - v_pos;
    float dist = length(ray);
    vec3 eye = ray / max(.0001,dist);
    vec3 n = v_normal * (dot(v_normal,eye)<0. ? -1. : 1.);
    vec3 col = v_color;
    float glow = v_ink.x;
    float mat = floor(v_ink.y+.5);
    float ndl = dot(n,u_sun);
    float shade = 1.0;
    if (u_style!=3. && u_hand < .5 && mat < 9.5 && ndl>.0 && glow < .96)
        shade=shadow(v_shadow.xyz,.00037 + .0008*(1.-max(ndl,0.)));

    vec3 ax=abs(n);
    vec2 uv=ax.y>.62 ? v_pos.xz : (ax.x>ax.z ? v_pos.zy : v_pos.xy);
    float coarse=grain(uv*.081);
    float grain1=grain(uv*.31);
    float wear=grain(uv*.0074);
    float mark=1.;
    if (mat==1.) {
        // Warm plaster, stained where it meets the footings.
        mark += .14*(coarse-.5) + .17*(wear-.5);
        mark *= 1.-.18*step(grain(uv*vec2(.26,.04)),.14)*step(wear,.56);
    } else if (mat==2.) {
        vec2 fibers=uv*vec2(.37,.009);
        mark+=.22*(grain(fibers)-.5)+.11*(grain(uv*vec2(.005,.32))-.5);
        mark*=.76+.24*smoothstep(.0,.012,abs(fract(uv.x*2.6)-.5));
    } else if (mat==3.||mat==4.) {
        vec2 p=uv * (mat==4.?vec2(.57,1.04):vec2(1.0,2.05));
        p.x+=.47*mod(floor(p.y),2.0);
        vec2 id=floor(p);
        float value=grain((id+.5)/256.);
        p+=.018*(grain1-.5);
        vec2 border=abs(fract(p)-.5);
        float seam=.5-max(border.x,border.y);
        float edge=1.-smoothstep(.002,.020+dist*.0005,seam);
        mark+=.13*(coarse-.5)+.21*(value-.5)+.18*(wear-.5);
        mark*=1.-.44*edge*(1.-smoothstep(11.,30.,dist));
        mark*=1.-.16*step(.73,grain1)*step(wear,.48);
    } else if (mat==5.) {
        mark+=.115*(grain(uv*vec2(.07,.66))-.5);
    } else if (mat==6.) {
        mark+=.28*step(.87,dot(eye,reflect(-u_sun,n)));
    } else if (mat==7.) {
        // Keep the crown and its shadow, but give a jumping camera room to
        // pass between the branches. The dither is anchored to the screen.
        float nearLeaf=u_style==1.?2.2:1.35;
        if (u_hand<.5 && dist<nearLeaf+.95) {
            float cover=smoothstep(nearLeaf,nearLeaf+.95,dist);
            if (cover<=grain(gl_FragCoord.xy/256.)) discard;
        }
        mark+=.28*(wear-.5)+.1*(coarse-.5);
    } else if (mat==8.) {
        // Leave the crosshair and the target directly underneath it clear.
        vec4 clip=u_camera*vec4(v_pos,1.);
        vec2 offset=clip.xy*vec2(1.5,1.)/clip.w;
        if (dot(offset,offset)<.0002) discard;
        // Keep enough adjacent samples to read the pattern after downscaling.
        if (mod(floor(gl_FragCoord.x*.25)+floor(gl_FragCoord.y),4.)<1.) discard;
        if (glow<1. && grain(gl_FragCoord.xy/256.)>=glow) discard;
        glow=1.;
    }
    col*=mark;
    // Explicit two-tone cel lighting with cool fill even on bright surfaces.
    float direct=smoothstep(.04,.105,ndl)*shade;
    float sky=clamp(n.y*.36+.64,0.,1.);
    vec3 ambient=mix(vec3(.43,.43,.56),u_shade*1.31,.55) + vec3(.12,.12,.15)*sky;
    vec3 sunlit=vec3(1.01,.965,.90)*(.92+.20*step(.63,ndl));
    if (u_style==1.) {
        ambient=vec3(.42,.59,.77) + vec3(.085,.07,.08)*sky;
        sunlit=vec3(1.01,1.0,.97)*(.93+.16*step(.62,ndl));
    } else if (u_style==2.) {
        ambient=vec3(.43,.52,.77) + vec3(.09,.08,.08)*sky;
        sunlit=vec3(1.06,1.02,.96)*(.95+.12*step(.7,ndl));
    }
    if (u_style==3. && u_hand<.5) {
        // Red torchlight, turquoise shafts, and soft contact along walls are
        // baked once per floor. Quantise the falloff so the light reads in ink.
        vec4 lightMap=texture2D(u_vault,v_pos.xz*u_vaultScale);
        float height=v_pos.y;
        float flicker=.972+.021*sin(u_clock*6.7+floor(v_pos.x*.12))+.012*sin(u_clock*14.3);
        float warm=lightMap.r*flicker*(1.-smoothstep(2.6,8.1,height));
        float cold=lightMap.g*(1.-.59*smoothstep(3.6,8.1,height));
        float contact=lightMap.b*(1.-smoothstep(.2,2.,height));
        float pool=warm+.72*cold;
        float fac=.63+.37*step(.27,dot(n,normalize(vec3(.5,.81,-.23))));
        float torch=(.54*warm+.32*smoothstep(.26,.30,warm)+.26*smoothstep(.70,.74,warm))*fac;
        float shaft=(.62*cold+.24*smoothstep(.37,.42,cold)+.28*smoothstep(.69,.74,cold))*fac;
        float lid=1.-.43*smoothstep(4.7,9.4,height);
        vec3 fill=vec3(.225,.26,.435)+vec3(.086,.122,.16)*sky;
        vec3 fire=vec3(1.62,.336,.038)*torch;
        vec3 moon=vec3(.034,.748,.961)*shaft;
        ambient=(fill+fire+moon)*lid*(1.-.56*contact);
        if(mat==4.){
            float beam=smoothstep(.39,.66,lightMap.a);
            vec3 shafts=mix(vec3(.055,.74,1.12),vec3(1.44,.41,.105),step(cold,warm));
            ambient=ambient*vec3(.91,.86,.88)+shafts*beam*(.56+.65*max(warm,cold));
        }
        if(mat==5.)ambient*=vec3(1.42,1.15,1.13);
        if(mat==6.)ambient+=vec3(.27,.18,.135)*step(.74,dot(eye,reflect(normalize(vec3(-.48,-1.,.44)),n)));
        direct=.08*fac*step(.57,pool);
    }
    if (u_hand>.5) {
        ambient = vec3(.56,.53,.65)+sky*.08;
        direct=smoothstep(.055,.115,dot(n,normalize(vec3(-.54,.87,.42))));
        sunlit=vec3(1.14,1.09,1.02);
    } else {
        sunlit*=1.-.19*u_weather;
    }
    vec3 result=col*mix(ambient,sunlit,direct);
    if (glow<.65 && direct<.6 && mat<9.) {
        vec2 paper=vec2(gl_FragCoord.x+gl_FragCoord.y,gl_FragCoord.x-gl_FragCoord.y);
        vec2 dotUv=fract(paper*.162)-.5;
        result*=1.-.13*step(dot(dotUv,dotUv),.072)*(1.-direct);
    }
    if (mat==9.) result=col;
    if (mat==10.) { result=col; glow=0.; }
    else result=mix(result,col*(.98+.16*glow),glow);
    float muzzle = u_flash*(u_hand>.5?.26:.45*max(0.,1.-dist/6.));
    result+=vec3(.86,.66,.27)*muzzle;
    float fog=1.-exp(-pow(dist/u_range,1.68));
    fog*=1.-.4*glow;
    if (u_style==0. && mat==9.) {
        // Distant crags retain a few ink planes even through the warm haze.
        float air=.84-.27*glow+.17*(1.-smoothstep(4.,26.,v_pos.y));
        result=col;
        fog=air*(.67+.33*smoothstep(29.,140.,dist));
    } else if (u_style==1. && mat==9.) {
        // Keep radio masts and the spillway legible against the mountains.
        result=col*mix(vec3(.56,.69,.91),vec3(1.,.98,.94),direct);
        fog*=.55;
    }
    if (u_hand<.5) result=mix(result,u_fog,clamp(fog,0.,.96));
    // Alpha is logarithmic eye distance for the ink contour post-process.
    float depth=u_hand>.5?.038+.14*min(dist,1.):
                          .23+.755*log(1.+min(dist,260.))/log(261.);
    // Zero identifies stippled pixels for the ink pass. Even the hands,
    // which use the nearest depth range, begin above .038.
    gl_FragColor=vec4(result,mat==8.?0.:depth);
}
