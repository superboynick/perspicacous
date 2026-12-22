#version 120
attribute vec3 a_position;
varying vec2 v_uv;
void main() {
    v_uv = a_position.xy*.5+.5;
    gl_Position=vec4(a_position.xy,0.,1.);
}
