#version 330
#extension GL_ARB_separate_shader_objects : require

void main() {
    #ifdef SABLE_WATER_VOLUME_CLOSE
    if (!gl_FrontFacing) discard;
    #else
    if (gl_FrontFacing) discard;
    #endif
}
