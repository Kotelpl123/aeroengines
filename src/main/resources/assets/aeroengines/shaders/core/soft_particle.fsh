#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

// Clouds: seen however thin they are, and not at all right in front of the eye.
void main() {
    vec4 cloud = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    cloud.a *= smoothstep(0.25, 1.75, vertexDistance);
    if (cloud.a < 0.004) {
        discard;
    }
    fragColor = linear_fog(cloud, vertexDistance, FogStart, FogEnd, FogColor);
}
