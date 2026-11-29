#version 330
#extension GL_ARB_separate_shader_objects : require

#ifdef ALPHA_CUTOUT
uniform sampler2D Sampler0;
layout(location = 3) in vec2 texCoord0;
#endif

void main() {
    #ifdef ALPHA_CUTOUT
    if (texture(Sampler0, texCoord0).a < ALPHA_CUTOUT) discard;
    #endif
}
