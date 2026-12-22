#version 120
attribute vec3 a_position;
attribute vec3 a_normal;
attribute vec4 a_color;
attribute vec2 a_texCoord0;
uniform mat4 u_camera;
uniform mat4 u_light;
varying vec4 v_shadow;
varying vec3 v_pos;
varying vec3 v_normal;
varying vec3 v_color;
varying vec2 v_ink;

void main() {
    v_pos = a_position;
    v_normal = a_normal;
    v_color = a_color.rgb;
    v_ink = a_texCoord0;
    v_shadow = u_light * vec4(a_position, 1.0);
    gl_Position = u_camera * vec4(a_position, 1.0);
}
