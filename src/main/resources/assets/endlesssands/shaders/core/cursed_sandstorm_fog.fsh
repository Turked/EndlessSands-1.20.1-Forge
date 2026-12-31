#version 150

uniform sampler2D SceneDepth;
uniform sampler2D SandTexture;
uniform mat4 InverseProjection;
uniform vec3 StormColor;
uniform vec2 StormRange;
uniform float MinimumFogOpacity;
uniform mat4 CameraToWorld;
uniform float QuicksandSurfaceDepth;
uniform vec2 QuicksandCameraOffset;
uniform int QuicksandSurfaceMask;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    float depth = texture(SceneDepth, texCoord).r;
    vec4 clipPos = vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    vec4 viewPos = InverseProjection * clipPos;
    vec3 view = viewPos.xyz / viewPos.w;
    float distance = length(view);
    float opacity = mix(MinimumFogOpacity, 1.0, smoothstep(StormRange.x, StormRange.y, distance));
    fragColor = vec4(StormColor, opacity);

    if (QuicksandSurfaceMask != 0) {
        vec3 ray = normalize((CameraToWorld * vec4(view, 0.0)).xyz);
        if (ray.y > 0.0) {
            float surfaceDistance = QuicksandSurfaceDepth / ray.y;
            if (surfaceDistance < min(distance, StormRange.y)) {
                vec2 surface = QuicksandCameraOffset + ray.xz * surfaceDistance;
                ivec2 cell = ivec2(floor(surface)) + ivec2(2);
                if (all(greaterThanEqual(cell, ivec2(0))) && all(lessThan(cell, ivec2(5)))
                        && (QuicksandSurfaceMask & (1 << (cell.y * 5 + cell.x))) != 0) {
                    vec3 sand = texture(SandTexture, fract(surface)).rgb * 0.65;
                    float surfaceFog = smoothstep(StormRange.x, StormRange.y, surfaceDistance);
                    fragColor = vec4(mix(sand, StormColor, surfaceFog), 1.0);
                }
            }
        }
    }
}
