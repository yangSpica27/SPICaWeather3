package me.spica.spicaweather3.ui.widget.rain

/** 同一套低饱和水材质用于融合水花和不支持浮点 FBO 时的单颗水珠。 */
internal object RainSplashShaders {
    private val lighting = """
        uniform vec2 u_resolution;
        uniform vec3 u_environment_top;
        uniform vec3 u_environment_bottom;
        uniform float u_night;
        uniform float u_light_side;
        vec4 shadeWater(vec3 normal, float coverage, float visibility, vec2 uv) {
            vec3 lightDir = normalize(vec3(u_light_side, -0.75, 0.6));
            vec3 halfDir = normalize(lightDir + vec3(0.0, 0.0, 1.0));
            float specular = pow(max(dot(normal, halfDir), 0.0), 10.0);
            vec3 environment = mix(u_environment_bottom, u_environment_top, uv.y);
            float gray = dot(environment, vec3(0.2126, 0.7152, 0.0722));
            vec3 ambient = mix(environment, vec3(gray), 0.65) * mix(1.5, 2.0, u_night);
            vec3 highlight = vec3(0.59, 0.55, 0.61) * specular * mix(0.5, 0.8, u_night);
            return vec4(ambient + highlight, coverage * visibility * 0.60);
        }
    """.trimIndent()

    val particleVertex = """
        #version 300 es
        layout(location = 0) in vec2 a_position;
        layout(location = 1) in float a_energy;
        layout(location = 2) in float a_opacity;
        layout(location = 3) in float a_scale;
        uniform vec2 u_resolution;
        uniform float u_pt_base;
        uniform float u_pt_range;
        out float v_energy;
        out float v_opacity;
        void main() {
            vec2 ndc = (a_position / u_resolution) * 2.0 - 1.0;
            gl_Position = vec4(ndc.x, -ndc.y, 0.0, 1.0);
            gl_PointSize = max(1.0, (u_pt_base + a_energy * u_pt_range) * a_scale);
            v_energy = a_energy;
            v_opacity = a_opacity;
        }
    """.trimIndent()

    val splatFragment = """
        #version 300 es
        precision highp float;
        in float v_energy;
        in float v_opacity;
        out vec4 fragColor;
        void main() {
            vec2 p = gl_PointCoord * 2.0 - 1.0;
            float r2 = dot(p, p);
            if (r2 > 1.0) discard;
            float density = exp(-r2 * 2.5) * mix(0.70, 0.95, v_energy);
            // RG 保存加权法线 XY，B 保存加权可见度，A 保存融合密度。
            // 渐隐不参与密度阈值，避免通过抬高阈值来模拟透明度导致突然消失。
            fragColor = vec4(p * density, v_opacity * density, density);
        }
    """.trimIndent()

    val compositeFragment = """
        #version 300 es
        precision highp float;
        uniform sampler2D u_fbo_tex;
        uniform float u_threshold;
        in vec2 v_uv;
        out vec4 fragColor;
        $lighting
        void main() {
            vec4 acc = texture(u_fbo_tex, v_uv);
            float density = acc.a;
            if (density < 0.005) discard;
            float coverage = smoothstep(u_threshold * 0.88, u_threshold * 1.12, density);
            float visibility = clamp(acc.b / density, 0.0, 1.0);
            if (coverage * visibility < 0.001) discard;
            vec2 normalXY = clamp(acc.rg / density, vec2(-1.0), vec2(1.0));
            float normalZ = sqrt(max(1.0 - dot(normalXY, normalXY), 0.001));
            vec3 normal = normalize(vec3(normalXY, normalZ));
            fragColor = shadeWater(normal, coverage, visibility, v_uv);
        }
    """.trimIndent()

    val fallbackFragment = """
        #version 300 es
        precision highp float;
        in float v_opacity;
        out vec4 fragColor;
        $lighting
        void main() {
            vec2 p = gl_PointCoord * 2.0 - 1.0;
            float r2 = dot(p, p);
            if (r2 > 1.0) discard;
            vec3 normal = vec3(p, sqrt(max(1.0 - r2, 0.0)));
            float coverage = 1.0 - smoothstep(0.65, 1.0, r2);
            fragColor = shadeWater(normal, coverage, v_opacity, gl_FragCoord.xy / u_resolution);
        }
    """.trimIndent()

    /** 同时平滑法线、可见度和密度，随后再裁切水体边界。 */
    val blurFragment = """
        #version 300 es
        precision highp float;
        uniform sampler2D u_source;
        uniform vec2 u_texel_step;
        in vec2 v_uv;
        out vec4 fragColor;
        void main() {
            vec4 sum = texture(u_source, v_uv) * 0.227027;
            sum += texture(u_source, v_uv + u_texel_step * 1.384615) * 0.316216;
            sum += texture(u_source, v_uv - u_texel_step * 1.384615) * 0.316216;
            sum += texture(u_source, v_uv + u_texel_step * 3.230769) * 0.070270;
            sum += texture(u_source, v_uv - u_texel_step * 3.230769) * 0.070270;
            fragColor = sum;
        }
    """.trimIndent()
}
