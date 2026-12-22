#version 120
void main() {
    // The orthographic light's depth is linear. Store it in two colour channels.
    float scaled = gl_FragCoord.z * 255.0;
    gl_FragColor = vec4(floor(scaled) / 255.0, fract(scaled), 0.0, 1.0);
}
