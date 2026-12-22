#version 120
attribute vec3 a_position;
uniform mat4 u_light;
void main() {
    gl_Position = u_light * vec4(a_position, 1.);
}
