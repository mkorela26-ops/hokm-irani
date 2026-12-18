package ir.hokm.irani

import android.app.Activity
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Real perspective 3D room prototype rendered with OpenGL ES 2.0. */
class ThreeDimensionalRoomActivity : Activity() {
    private var roomSurface: GLSurfaceView? = null

    override fun onResume() {
        super.onResume()
        roomSurface?.onResume()
    }

    override fun onPause() {
        roomSurface?.onPause()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val style = getSharedPreferences("hokm_game_settings", MODE_PRIVATE).getInt("room_style", 0).coerceIn(0, 9)
        val gl = createIranianRoomSurface(this, style)
        roomSurface = gl
        val root = FrameLayout(this)
        root.addView(gl, FrameLayout.LayoutParams(-1, -1))
        val caption = TextView(this).apply {
            text = "پیش‌نمایش سه‌بعدی خانه ایرانی  •  نسخه آزمایشی"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFE6B5.toInt())
            setBackgroundColor(0x990E241D.toInt())
            setPadding(16, 18, 16, 18)
        }
        root.addView(caption, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val back = TextView(this).apply {
            text = "بازگشت"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xCC7A4A25.toInt())
            setPadding(24, 14, 24, 14)
            setOnClickListener { finish() }
        }
        root.addView(back, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = 28 })
        setContentView(root)
    }
}


/** Shared 3D room surface used by both preview and the live card table. */
internal fun createIranianRoomSurface(context: Context, roomStyle: Int): GLSurfaceView {
    val renderer = IranianRoomRenderer(roomStyle.coerceIn(0, 9))
    var previousX = 0f
    var previousY = 0f
    return GLSurfaceView(context).apply {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(MultisampleConfigChooser())
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        // The room is static between gestures; render only when the surface is
        // created/resized or the camera changes, avoiding needless GPU/battery use.
        renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { previousX = event.x; previousY = event.y; true }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - previousX
                    val dy = event.y - previousY
                    previousX = event.x
                    previousY = event.y
                    queueEvent { renderer.rotateCamera(dx, dy); requestRender() }
                    true
                }
                else -> true
            }
        }
    }
}

/** Prefer a 4x MSAA framebuffer, then gracefully fall back on devices without it. */
private class MultisampleConfigChooser : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        // Prefer antialiasing and a stencil buffer, but progressively relax optional
        // framebuffer requirements for devices with more limited EGL drivers.
        val sampleCandidates = intArrayOf(4, 2, 0)
        val depthStencilCandidates = arrayOf(
            intArrayOf(24, 8),
            intArrayOf(24, 0),
            intArrayOf(16, 0)
        )
        for (samples in sampleCandidates) {
            for (depthStencil in depthStencilCandidates) {
                val attributes = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8,
                    EGL10.EGL_GREEN_SIZE, 8,
                    EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_ALPHA_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, depthStencil[0],
                    EGL10.EGL_STENCIL_SIZE, depthStencil[1],
                    EGL10.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0,
                    EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_RENDERABLE_TYPE, 4,
                    EGL10.EGL_NONE
                )
                val count = IntArray(1)
                if (!egl.eglChooseConfig(display, attributes, null, 0, count) || count[0] <= 0) continue
                val configs = arrayOfNulls<EGLConfig>(count[0])
                if (egl.eglChooseConfig(display, attributes, configs, configs.size, count)) {
                    configs.firstOrNull { it != null }?.let { return it }
                }
            }
        }
        throw IllegalArgumentException("No suitable OpenGL ES 2 framebuffer configuration")
    }
}

private class IranianRoomRenderer(private val roomStyle: Int) : GLSurfaceView.Renderer {
    companion object {
        private val PAIR_TABLE_X = floatArrayOf(-0.92f, 0.92f)
        private val PAIR_TABLE_Z = floatArrayOf(-0.72f, 0.72f)
        private val PAIR_COLUMN_X = floatArrayOf(-2.05f, 2.05f)
        private val PAIR_JEWEL_X = floatArrayOf(-0.55f, 0.55f)
        private val PAIR_PILASTER_X = floatArrayOf(-1.88f, 1.88f)
        private val FIVE_BEAM_X = floatArrayOf(-3.2f, -1.6f, 0f, 1.6f, 3.2f)
        private val PAIR_WINDOW_X = floatArrayOf(-2.75f, 2.75f)
        private val THREE_LATTICE_X = floatArrayOf(-0.31f, 0f, 0.31f)
        private val THREE_LATTICE_Y = floatArrayOf(2.05f, 2.55f, 3.05f)
        private val PAIR_WALL_X = floatArrayOf(-3.65f, 3.65f)
        private val PAIR_IWAN_X = floatArrayOf(-2.2f, 2.2f)
        private val PAIR_SIGNS = floatArrayOf(-1f, 1f)
        private val SIX_PANEL_X = floatArrayOf(-3.25f, -2.35f, -1.45f, 1.45f, 2.35f, 3.25f)
        private val FIVE_JOIST_Z = floatArrayOf(-2.8f, -1.4f, 0f, 1.4f, 2.8f)
    }

    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var colorHandle = 0
    private var materialHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var normalMatrixHandle = 0
    private var cameraPositionHandle = 0
    private var lightPositionsHandle = 0
    private var lightColorsHandle = 0
    private val projection = FloatArray(16)
    @Volatile private var cameraAngle = 0f
    @Volatile private var cameraElevation = 0.18f

    fun rotateCamera(deltaX: Float, deltaY: Float) {
        cameraAngle += deltaX * 0.006f
        cameraElevation = (cameraElevation - deltaY * 0.0035f).coerceIn(-0.12f, 0.72f)
    }
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val modelView = FloatArray(16)
    private val mvp = FloatArray(16)
    private val normalMatrix = FloatArray(16)
    // Reused uniform buffers: never allocate lighting arrays in the render loop.
    private val lightPositions = floatArrayOf(-2.8f, 3.2f, -1.8f, 2.6f, 3.0f, 1.4f, 0.0f, 2.8f, -3.0f)
    private val lightColors = floatArrayOf(3.8f, 2.7f, 1.7f, 1.8f, 2.4f, 3.2f, 2.5f, 1.5f, 0.8f)
    private val roomFloorColors = arrayOf(
        floatArrayOf(0.48f,0.19f,0.12f), floatArrayOf(0.29f,0.34f,0.29f),
        floatArrayOf(0.23f,0.29f,0.20f), floatArrayOf(0.35f,0.22f,0.16f),
        floatArrayOf(0.31f,0.25f,0.18f), floatArrayOf(0.25f,0.31f,0.25f),
        floatArrayOf(0.18f,0.29f,0.25f), floatArrayOf(0.36f,0.24f,0.16f),
        floatArrayOf(0.31f,0.19f,0.13f), floatArrayOf(0.22f,0.28f,0.30f)
    )
    private val roomWallColors = arrayOf(
        floatArrayOf(0.49f,0.27f,0.16f), floatArrayOf(0.72f,0.61f,0.43f),
        floatArrayOf(0.48f,0.39f,0.25f), floatArrayOf(0.58f,0.43f,0.34f),
        floatArrayOf(0.55f,0.39f,0.25f), floatArrayOf(0.47f,0.55f,0.39f),
        floatArrayOf(0.30f,0.48f,0.40f), floatArrayOf(0.55f,0.36f,0.22f),
        floatArrayOf(0.61f,0.37f,0.23f), floatArrayOf(0.37f,0.48f,0.52f)
    )
    private val roomSideColors = arrayOf(
        floatArrayOf(0.57f,0.36f,0.23f), floatArrayOf(0.48f,0.39f,0.29f),
        floatArrayOf(0.35f,0.43f,0.28f), floatArrayOf(0.43f,0.32f,0.27f),
        floatArrayOf(0.44f,0.31f,0.20f), floatArrayOf(0.38f,0.47f,0.32f),
        floatArrayOf(0.25f,0.40f,0.34f), floatArrayOf(0.43f,0.29f,0.18f),
        floatArrayOf(0.49f,0.28f,0.18f), floatArrayOf(0.30f,0.40f,0.45f)
    )
    private lateinit var cube: Mesh
    private lateinit var tableTop: Mesh
    private lateinit var tableRim: Mesh
    private lateinit var archBand: Mesh
    private lateinit var column: Mesh
    private lateinit var goldRing: Mesh
    private lateinit var accentRing: Mesh
    private lateinit var tableJewel: Mesh
    private lateinit var lanternBody: Mesh
    private lateinit var lanternCap: Mesh
    private lateinit var lanternChain: Mesh
    private lateinit var lanternRib: Mesh
    private lateinit var lanternFinial: Mesh

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.10f, 0.075f, 0.055f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        val vertex = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat4 uNormalMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vec4 worldPosition = uModel * vec4(aPosition, 1.0);
                vWorldPosition = worldPosition.xyz;
                vNormal = normalize((uNormalMatrix * vec4(aNormal, 0.0)).xyz);
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uMaterial;
            uniform vec3 uCameraPosition;
            uniform vec3 uLightPositions[3];
            uniform vec3 uLightColors[3];
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            float distributionGGX(vec3 n, vec3 h, float roughness) {
                float a = roughness * roughness;
                float a2 = a * a;
                float nh = max(dot(n, h), 0.0);
                float d = nh * nh * (a2 - 1.0) + 1.0;
                return a2 / max(3.14159265 * d * d, 0.0001);
            }
            float geometrySchlick(float nv, float roughness) {
                float r = roughness + 1.0;
                float k = (r * r) / 8.0;
                return nv / max(nv * (1.0 - k) + k, 0.0001);
            }
            vec3 fresnelSchlick(float hv, vec3 f0) {
                return f0 + (1.0 - f0) * pow(1.0 - hv, 5.0);
            }
            void main() {
                vec3 n = normalize(vNormal);
                vec3 viewDir = normalize(uCameraPosition - vWorldPosition);
                vec3 baseColor = uColor.rgb;
                float roughness = 0.48;
                float metallic = 0.08;
                if (uMaterial > 0.5 && uMaterial < 1.5) {
                    float grain = sin(vWorldPosition.x * 31.0 + sin(vWorldPosition.z * 7.0) * 2.2);
                    float pores = sin(vWorldPosition.x * 113.0 + vWorldPosition.z * 19.0) * 0.035;
                    baseColor *= 0.94 + 0.045 * grain + pores;
                    roughness = 0.30;
                    metallic = 0.12;
                } else if (uMaterial > 1.5 && uMaterial < 2.5) {
                    // Dense Persian carpet weave, repeating boteh-like geometry and central medallion.
                    vec2 uv = vWorldPosition.xz;
                    vec2 cell = fract(uv * vec2(3.0, 2.2)) - 0.5;
                    float border = smoothstep(0.43, 0.48, max(abs(cell.x), abs(cell.y)));
                    float diamond = smoothstep(0.24, 0.19, abs(cell.x) + abs(cell.y));
                    float floral = 0.5 + 0.5 * cos(atan(cell.y, cell.x) * 8.0) * cos(length(cell) * 42.0);
                    float medallion = smoothstep(0.48, 0.40, length(uv * vec2(0.42, 0.30)));
                    float weave = 0.5 + 0.5 * sin(uv.x * 185.0) * sin(uv.y * 170.0);
                    float ornament = max(border * 0.72, max(diamond * floral, medallion * floral * 0.78));
                    baseColor *= 0.82 + ornament * 0.34 + weave * 0.045;
                    roughness = 0.91;
                    metallic = 0.0;
                } else if (uMaterial > 2.5 && uMaterial < 3.5) {
                    // Fine woven upholstery with subtle cross-thread highlights.
                    float warp = 0.5 + 0.5 * sin(vWorldPosition.x * 155.0);
                    float weft = 0.5 + 0.5 * sin(vWorldPosition.z * 155.0);
                    float thread = (warp * weft - 0.25) * 0.16;
                    baseColor *= 0.91 + thread + 0.035 * sin(vWorldPosition.x * 24.0 + vWorldPosition.z * 17.0);
                    roughness = 0.94;
                    metallic = 0.0;
                } else if (uMaterial > 3.5 && uMaterial < 4.5) {
                    // Hand-finished lime plaster: soft mottling, fine pores and vertical trowel marks.
                    float broad = sin(vWorldPosition.x * 2.7 + sin(vWorldPosition.y * 1.8)) *
                                  sin(vWorldPosition.y * 3.4 + vWorldPosition.z * 0.7);
                    float pores = sin(vWorldPosition.x * 47.0 + vWorldPosition.y * 61.0) *
                                  sin(vWorldPosition.y * 53.0 - vWorldPosition.z * 37.0);
                    float trowel = sin(vWorldPosition.y * 17.0 + sin(vWorldPosition.x * 4.0) * 0.8);
                    baseColor *= 0.965 + broad * 0.018 + pores * 0.009 + trowel * 0.012;
                    roughness = 0.98;
                    metallic = 0.0;
                } else if (uMaterial > 4.5 && uMaterial < 5.5) {
                    // Hand-set glazed Persian tiles with visible grout and subtle glaze variation.
                    vec2 uv = vWorldPosition.xy * vec2(3.2, 2.8);
                    vec2 cell = fract(uv) - 0.5;
                    float grout = step(0.465, max(abs(cell.x), abs(cell.y)));
                    float star = 1.0 - smoothstep(0.08, 0.34, abs(cell.x) + abs(cell.y));
                    float glaze = 0.5 + 0.5 * sin(vWorldPosition.x * 9.0) * sin(vWorldPosition.y * 11.0);
                    baseColor *= 0.78 + star * 0.20 + glaze * 0.07;
                    baseColor = mix(baseColor, baseColor * 0.52, grout * 0.48);
                    roughness = 0.24;
                    metallic = 0.12;
                } else if (uMaterial > 5.5 && uMaterial < 6.5) {
                    // Worn stone floor slabs with fine joints and slight mineral variation.
                    vec2 uv = vWorldPosition.xz * vec2(1.45, 1.25);
                    vec2 cell = fract(uv) - 0.5;
                    float joint = step(0.475, max(abs(cell.x), abs(cell.y)));
                    float mineral = sin(vWorldPosition.x * 13.0 + vWorldPosition.z * 7.0) *
                                    sin(vWorldPosition.z * 17.0 - vWorldPosition.x * 4.0);
                    baseColor *= 0.91 + mineral * 0.035;
                    baseColor = mix(baseColor, baseColor * 0.58, joint * 0.42);
                    roughness = 0.82;
                    metallic = 0.0;
                }
                vec3 f0 = mix(vec3(0.04), baseColor, metallic);
                vec3 directLight = vec3(0.0);
                for (int i = 0; i < 3; i++) {
                    vec3 toLight = uLightPositions[i] - vWorldPosition;
                    float distanceToLight = length(toLight);
                    vec3 l = normalize(toLight);
                    vec3 h = normalize(viewDir + l);
                    float nl = max(dot(n, l), 0.0);
                    float nv = max(dot(n, viewDir), 0.001);
                    float attenuation = 1.0 / (1.0 + 0.075 * distanceToLight + 0.018 * distanceToLight * distanceToLight);
                    vec3 radiance = uLightColors[i] * attenuation;
                    float d = distributionGGX(n, h, roughness);
                    float g = geometrySchlick(nv, roughness) * geometrySchlick(max(dot(n, l), 0.0), roughness);
                    vec3 f = fresnelSchlick(max(dot(h, viewDir), 0.0), f0);
                    vec3 specular = (d * g * f) / max(4.0 * nv * max(nl, 0.001), 0.001);
                    vec3 kd = (1.0 - f) * (1.0 - metallic);
                    directLight += (kd * baseColor / 3.14159265 + specular) * radiance * nl;
                }
                float ambientOcclusion = 0.92 + 0.08 * max(n.y, 0.0);
                vec3 ambient = baseColor * vec3(0.24, 0.20, 0.15) * ambientOcclusion;
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);
                vec3 litColor = ambient + directLight + baseColor * 0.035 * rim;
                vec3 mapped = litColor / (litColor + vec3(1.0));
                vec3 displayColor = pow(max(mapped, vec3(0.0)), vec3(1.0 / 2.2));
                gl_FragColor = vec4(displayColor, uColor.a);
            }
        """.trimIndent()
        program = linkProgram(vertex, fragment)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        normalHandle = GLES20.glGetAttribLocation(program, "aNormal")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        materialHandle = GLES20.glGetUniformLocation(program, "uMaterial")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        modelHandle = GLES20.glGetUniformLocation(program, "uModel")
        normalMatrixHandle = GLES20.glGetUniformLocation(program, "uNormalMatrix")
        cameraPositionHandle = GLES20.glGetUniformLocation(program, "uCameraPosition")
        lightPositionsHandle = GLES20.glGetUniformLocation(program, "uLightPositions[0]")
        lightColorsHandle = GLES20.glGetUniformLocation(program, "uLightColors[0]")
        cube = makeCube()
        tableTop = makeCylinder(1f, 0.12f, 64)
        tableRim = makeCylinder(1.035f, 0.075f, 96)
        archBand = makeArchBand(1.0f, 0.82f, 0.12f, 48)
        column = makeCylinder(0.16f, 1.0f, 32)
        goldRing = makeCylinder(1.0f, 0.018f, 96)
        accentRing = makeCylinder(0.98f, 0.012f, 64)
        tableJewel = makeCylinder(0.035f, 0.012f, 24)
        lanternBody = makeCylinder(0.30f, 0.36f, 8)
        lanternCap = makeCylinder(0.34f, 0.045f, 8)
        lanternChain = makeCylinder(0.035f, 0.22f, 16)
        lanternRib = makeCylinder(0.075f, 0.035f, 24)
        lanternFinial = makeCylinder(0.10f, 0.11f, 8)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(projection, 0, 42f, ratio, 0.1f, 40f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        val horizontalRadius = kotlin.math.cos(cameraElevation) * 7.6f
        val eyeX = kotlin.math.sin(cameraAngle) * horizontalRadius
        val eyeZ = kotlin.math.cos(cameraAngle) * horizontalRadius
        val eyeY = 1.05f + kotlin.math.sin(cameraElevation) * 7.6f
        Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, 0f, 1.05f, 0f, 0f, 1f, 0f)
        GLES20.glUniform3f(cameraPositionHandle, eyeX, eyeY, eyeZ)
        GLES20.glUniform3fv(lightPositionsHandle, 3, lightPositions, 0)
        GLES20.glUniform3fv(lightColorsHandle, 3, lightColors, 0)
        val scene = roomStyle.coerceIn(0, 9)
        val timberHouse = scene == 0 || scene == 2 || scene == 5 || scene == 8
        val floorColor = roomFloorColors[scene]
        val rearWallColor = roomWallColors[scene]
        val sideWallColor = roomSideColors[scene]
        val stoneFloor = scene == 1 || scene == 3 || scene == 4 || scene == 6 || scene == 7 || scene == 9
        draw(cube, 0f, -0.18f, 0f, 8.5f, 0.18f, 8.5f, floorColor[0], floorColor[1], floorColor[2], 1f,
            if (stoneFloor) 6f else 1f)
        draw(cube, 0f, 2.35f, -3.8f, 8.5f, 4.8f, 0.18f, rearWallColor[0], rearWallColor[1], rearWallColor[2], 1f, 4f)
        draw(cube, -4.1f, 2.25f, 0f, 0.18f, 4.5f, 8f, sideWallColor[0], sideWallColor[1], sideWallColor[2], 1f, 4f)
        draw(cube, 4.1f, 2.25f, 0f, 0.18f, 4.5f, 8f, sideWallColor[0], sideWallColor[1], sideWallColor[2], 1f, 4f)
        // Deep red Persian rug with a gold woven border.
        if (timberHouse) {
            draw(cube, 0f, 0.025f, 0f, 3.8f, 0.035f, 4.6f, 0.39f, 0.075f, 0.09f, 1f, 2f)
        } else {
            draw(cube, 0f, 0.025f, 0f, 3.8f, 0.035f, 4.6f, 0.035f, 0.22f, 0.19f, 1f, 2f)
        }
        draw(cube, 0f, 0.047f, -2.18f, 3.55f, 0.012f, 0.035f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, 0f, 0.047f, 2.18f, 3.55f, 0.012f, 0.035f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, -1.82f, 0.047f, 0f, 0.035f, 0.012f, 2.15f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, 1.82f, 0.047f, 0f, 0.035f, 0.012f, 2.15f, 0.82f, 0.62f, 0.31f, 1f)
        // Carved table pedestal and four feet.
        draw(cube, 0f, 0.55f, 0f, 0.28f, 0.55f, 0.28f, 0.25f, 0.095f, 0.055f, 1f)
        for (x in PAIR_TABLE_X) for (z in PAIR_TABLE_Z) {
            draw(cube, x, 0.34f, z, 0.13f, 0.34f, 0.13f, 0.22f, 0.075f, 0.04f, 1f)
        }
        draw(tableRim, 0f, 1.13f, 0f, 1.9f, 1f, 1.38f, 0.72f, 0.40f, 0.17f, 1f)
        draw(tableTop, 0f, 1.205f, 0f, 1.84f, 1f, 1.32f, 0.34f, 0.12f, 0.065f, 1f, 1f)
        // Four traditional carved wooden chairs with upholstered burgundy seats.
        drawChair(0f, 2.65f, 1f, 0f)
        drawChair(0f, -2.65f, -1f, 0f)
        drawChair(2.65f, 0f, 0f, 1f)
        drawChair(-2.65f, 0f, 0f, -1f)
        // Live room animation: subtle lantern sway and warm light pulse.
        val time = System.nanoTime() / 1_000_000_000.0
        val sway = kotlin.math.sin(time * 1.25).toFloat() * 0.035f
        val pulse = 0.88f + 0.12f * kotlin.math.sin(time * 2.1).toFloat()
        drawLantern(-2.45f, -1.35f + sway, 0.95f * pulse)
        drawLantern(0f, -1.65f - sway, 1.0f * pulse)
        drawLantern(2.45f, -1.35f + sway, 0.90f * pulse)
        // Gold inlay rings on the tabletop.
        draw(accentRing, 0f, 1.272f, 0f, 1.72f, 1f, 1.20f, 0.83f, 0.64f, 0.34f, 1f)
        // A true curved 3D iwan frame: extruded arch mesh, not a flat painted arch.
        draw(archBand, 0f, 2.45f, -3.48f, 1.78f, 1.42f, 1f,
            if (timberHouse) 0.43f else 0.035f,
            if (timberHouse) 0.20f else 0.34f,
            if (timberHouse) 0.10f else 0.31f, 1f, 1f)
        // Turned architectural columns with layered bases and capitals.
        for (x in PAIR_COLUMN_X) {
            draw(column, x, 2.12f, -3.42f, 1f, 1.05f, 1f,
                if (timberHouse) 0.30f else 0.08f,
                if (timberHouse) 0.13f else 0.34f,
                if (timberHouse) 0.065f else 0.30f, 1f, 1f)
            draw(tableRim, x, 1.12f, -3.42f, 0.24f, 1f, 0.24f, 0.72f, 0.49f, 0.22f, 1f)
            draw(tableRim, x, 3.14f, -3.42f, 0.27f, 1f, 0.27f, 0.78f, 0.57f, 0.27f, 1f)
            draw(tableRim, x, 3.31f, -3.42f, 0.20f, 1f, 0.20f, 0.40f, 0.19f, 0.09f, 1f)
        }
        // Raised concentric gold inlay on the table and carved furniture details.
        draw(goldRing, 0f, 1.285f, 0f, 1.57f, 1f, 1.08f, 0.86f, 0.66f, 0.34f, 1f)
        for (x in PAIR_JEWEL_X) {
            draw(tableJewel, x, 1.30f, 0f, 1f, 1f, 1f, 0.95f, 0.77f, 0.43f, 1f)
        }

        // Traditional arched niche and colored stained-glass panels.
        draw(cube, 0f, 2.0f, -3.68f, 1.65f, 1.55f, 0.06f, if (timberHouse) 0.28f else 0.10f, if (timberHouse) 0.12f else 0.25f, if (timberHouse) 0.09f else 0.22f, 1f)
        // Carved timber pilasters framing the alcove, with stepped bases and gilded capitals.
        for (x in PAIR_PILASTER_X) {
            draw(cube, x, 1.18f, -3.49f, 0.19f, 1.18f, 0.17f, 0.31f, 0.13f, 0.075f, 1f, 1f)
            draw(cube, x, 1.18f, -3.30f, 0.045f, 0.92f, 0.018f, 0.78f, 0.54f, 0.22f, 1f)
            draw(cube, x, 0.12f, -3.47f, 0.31f, 0.12f, 0.25f, 0.55f, 0.29f, 0.13f, 1f)
            draw(cube, x, 2.43f, -3.47f, 0.32f, 0.13f, 0.25f, 0.72f, 0.48f, 0.19f, 1f)
            draw(cube, x, 2.62f, -3.47f, 0.25f, 0.07f, 0.21f, 0.38f, 0.18f, 0.09f, 1f)
        }
        // Layered cornice and warm timber ceiling beams add architectural depth.
        draw(cube, 0f, 4.35f, -3.56f, 4.0f, 0.10f, 0.22f, 0.35f, 0.17f, 0.09f, 1f, 1f)
        draw(cube, 0f, 4.18f, -3.55f, 3.85f, 0.035f, 0.24f, 0.76f, 0.51f, 0.22f, 1f)
        for (x in FIVE_BEAM_X) {
            draw(cube, x, 4.05f, -3.30f, 0.045f, 0.12f, 0.12f, 0.68f, 0.43f, 0.18f, 1f)
        }
        for (i in 0..3) {
            draw(cube, -1.05f + i * 0.70f, 2.65f, -3.56f, 0.28f, 0.48f, 0.035f,
                if (i % 2 == 0) 0.12f else 0.46f, if (i % 2 == 0) 0.40f else 0.20f, 0.35f, 1f)
        }

        // Room-specific built 3D props; these are lit meshes, not a background image.
        when (scene) {
            0 -> { // Tea house: samovar stand and tea service.
                draw(cube, 0f, 0.34f, -2.72f, 0.92f, 0.08f, 0.46f, 0.34f, 0.16f, 0.075f, 1f, 1f)
                draw(column, 0f, 0.92f, -2.72f, 0.30f, 0.48f, 0.30f, 0.76f, 0.53f, 0.22f, 1f, 1f)
                draw(tableRim, 0f, 1.43f, -2.72f, 0.38f, 1f, 0.38f, 0.83f, 0.62f, 0.30f, 1f)
                for (x in floatArrayOf(-0.58f, 0.58f)) {
                    draw(cube, x, 0.49f, -2.05f, 0.13f, 0.16f, 0.13f, 0.72f, 0.13f, 0.10f, 1f)
                    draw(tableRim, x, 0.67f, -2.05f, 0.15f, 1f, 0.15f, 0.91f, 0.78f, 0.54f, 1f)
                }
            }
            1 -> { // Qajar salon: a large framed stained-glass screen.
                draw(cube, 0f, 2.62f, -3.30f, 1.42f, 1.02f, 0.10f, 0.76f, 0.58f, 0.28f, 1f, 1f)
                draw(cube, 0f, 2.62f, -3.18f, 1.22f, 0.84f, 0.035f, 0.12f, 0.34f, 0.35f, 1f)
                for (x in floatArrayOf(-0.78f, -0.39f, 0f, 0.39f, 0.78f)) {
                    draw(cube, x, 2.62f, -3.12f, 0.025f, 0.78f, 0.025f, 0.88f, 0.69f, 0.43f, 1f)
                }
                for (y in floatArrayOf(2.22f, 2.62f, 3.02f)) {
                    draw(cube, 0f, y, -3.12f, 1.18f, 0.025f, 0.025f, 0.88f, 0.69f, 0.43f, 1f)
                }
            }
            8 -> { // Adobe house: thick mud-brick alcove and clay jars.
                draw(cube, 0f, 1.55f, -3.12f, 1.55f, 1.35f, 0.28f, 0.53f, 0.27f, 0.13f, 1f)
                for (x in floatArrayOf(-2.85f, 2.85f)) {
                    draw(column, x, 0.66f, -2.10f, 0.34f, 0.62f, 0.34f, 0.48f, 0.22f, 0.12f, 1f)
                    draw(tableRim, x, 1.32f, -2.10f, 0.40f, 1f, 0.40f, 0.61f, 0.31f, 0.16f, 1f)
                }
            }
            2, 6 -> {
                draw(tableRim, 0f, 0.20f, -2.35f, 0.95f, 1f, 0.72f, 0.72f, 0.67f, 0.48f, 1f)
                draw(tableTop, 0f, 0.29f, -2.35f, 0.82f, 1f, 0.60f, 0.12f, 0.39f, 0.43f, 1f)
                for (x in PAIR_SIGNS) {
                    draw(cube, x * 3.05f, 0.34f, -1.7f, 0.42f, 0.34f, 0.42f, 0.22f, 0.35f, 0.16f, 1f)
                    draw(column, x * 3.05f, 0.92f, -1.7f, 0.24f, 0.72f, 0.24f, 0.30f, 0.22f, 0.12f, 1f)
                    draw(tableRim, x * 3.05f, 1.68f, -1.7f, 0.58f, 1f, 0.58f, 0.20f, 0.39f, 0.17f, 1f)
                }
            }
            3, 4, 7 -> {
                for (x in PAIR_SIGNS) {
                    draw(cube, x * 3.05f, 1.05f, -2.45f, 0.72f, 0.08f, 0.58f, 0.34f, 0.17f, 0.08f, 1f, 1f)
                    draw(cube, x * 3.05f, 1.72f, -2.85f, 0.68f, 0.07f, 0.12f, 0.48f, 0.27f, 0.12f, 1f, 1f)
                    for (level in 0..2) draw(cube, x * 3.05f, 1.28f + level * 0.34f, -2.42f, 0.055f, 0.14f, 0.48f, 0.72f, 0.48f, 0.22f, 1f)
                }
            }
            5, 9 -> {
                for (x in FIVE_BEAM_X) draw(cube, x * 0.88f, 3.78f, -3.1f, 0.075f, 0.16f, 0.62f, 0.26f, 0.12f, 0.06f, 1f, 1f)
                draw(cube, 0f, 0.48f, -2.9f, 1.05f, 0.42f, 0.30f, 0.26f, 0.27f, 0.25f, 1f)
                draw(cube, 0f, 0.92f, -2.9f, 0.62f, 0.035f, 0.20f, 0.12f, 0.36f, 0.28f, 1f)
            }
        }
        // Architecture differs by house, not just by its color palette.
        if (timberHouse || scene == 5 || scene == 9) {
            // Old Iranian timber house: two tall wooden lattice windows.
            for (x in PAIR_WINDOW_X) {
                draw(cube, x, 2.55f, -3.57f, 0.62f, 1.18f, 0.055f, 0.20f, 0.095f, 0.055f, 1f)
                draw(cube, x, 2.55f, -3.49f, 0.49f, 1.04f, 0.025f, 0.12f, 0.31f, 0.35f, 1f)
                for (offset in THREE_LATTICE_X) {
                    draw(cube, x + offset, 2.55f, -3.44f, 0.025f, 1.02f, 0.025f, 0.77f, 0.53f, 0.25f, 1f)
                }
                for (y in THREE_LATTICE_Y) {
                    draw(cube, x, y, -3.43f, 0.49f, 0.025f, 0.025f, 0.77f, 0.53f, 0.25f, 1f)
                }
            }
            // Exposed timber ceiling joists and carved beam ends.
            for (z in FIVE_JOIST_Z) {
                draw(cube, 0f, 4.35f, z, 4.0f, 0.075f, 0.11f, 0.31f, 0.15f, 0.075f, 1f)
            }
            for (x in PAIR_WALL_X) {
                draw(cube, x, 2.35f, -3.47f, 0.16f, 2.0f, 0.16f, 0.30f, 0.14f, 0.07f, 1f)
            }
            // Deep stepped timber skirting and ceiling cornice give the old
            // house a more convincing architectural frame.
            draw(cube, 0f, 0.18f, -3.48f, 3.92f, 0.10f, 0.09f, 0.24f, 0.105f, 0.052f, 1f, 1f)
            draw(cube, -3.98f, 0.18f, 0f, 0.09f, 0.10f, 3.42f, 0.24f, 0.105f, 0.052f, 1f, 1f)
            draw(cube, 3.98f, 0.18f, 0f, 0.09f, 0.10f, 3.42f, 0.24f, 0.105f, 0.052f, 1f, 1f)
            draw(cube, 0f, 4.12f, -3.50f, 3.95f, 0.09f, 0.12f, 0.68f, 0.43f, 0.19f, 1f, 1f)
            for (x in PAIR_WALL_X) {
                draw(cube, x, 4.10f, 0f, 0.09f, 0.09f, 3.40f, 0.68f, 0.43f, 0.19f, 1f, 1f)
            }
        } else {
            // Qajar-inspired tiled reception room: turquoise tile dado, repeated
            // framed panels, a broad ceremonial iwan and a ribbed plaster ceiling.
            draw(cube, 0f, 0.78f, -3.57f, 4.0f, 0.72f, 0.055f, 0.035f, 0.30f, 0.28f, 1f, 5f)
            // Fine grout lines make the turquoise dado read as individual
            // hand-set tiles instead of a single flat color panel.
            for (x in floatArrayOf(-3.5f, -2.8f, -2.1f, -1.4f, -0.7f, 0f, 0.7f, 1.4f, 2.1f, 2.8f, 3.5f)) {
                draw(cube, x, 0.78f, -3.505f, 0.012f, 0.69f, 0.012f, 0.12f, 0.43f, 0.39f, 1f)
            }
            for (y in floatArrayOf(0.20f, 0.55f, 0.90f, 1.25f)) {
                draw(cube, 0f, y, -3.505f, 3.94f, 0.012f, 0.012f, 0.12f, 0.43f, 0.39f, 1f)
            }
            for (x in SIX_PANEL_X) {
                draw(cube, x, 2.25f, -3.54f, 0.34f, 0.82f, 0.045f, 0.045f, 0.38f, 0.34f, 1f)
                draw(cube, x, 2.25f, -3.48f, 0.27f, 0.68f, 0.018f, 0.11f, 0.49f, 0.43f, 1f)
                draw(cube, x, 2.25f, -3.45f, 0.035f, 0.62f, 0.018f, 0.84f, 0.70f, 0.43f, 1f)
            }
            // Wide raised iwan frame with layered turquoise and ivory bands.
            for (x in PAIR_IWAN_X) {
                draw(cube, x, 2.30f, -3.43f, 0.14f, 1.55f, 0.16f, 0.05f, 0.31f, 0.29f, 1f)
                draw(cube, x, 3.83f, -3.43f, 2.20f, 0.13f, 0.16f, 0.05f, 0.31f, 0.29f, 1f)
                draw(cube, x, 3.66f, -3.39f, 0.11f, 0.045f, 0.12f, 0.82f, 0.69f, 0.46f, 1f)
            }
            for (x in FIVE_BEAM_X) {
                draw(cube, x, 4.32f, -3.10f, 0.07f, 0.12f, 0.32f, 0.84f, 0.72f, 0.51f, 1f)
            }
        }

        // Fine architectural finish: raised stone borders, individual floor inlays,
        // layered wall skirting and a timber ceiling frame give the room real depth.
        val trim = if (timberHouse) floatArrayOf(0.42f, 0.22f, 0.11f) else floatArrayOf(0.72f, 0.57f, 0.34f)
        for (z in floatArrayOf(-3.55f, 3.55f)) {
            draw(cube, 0f, 0.055f, z, 3.98f, 0.055f, 0.045f, trim[0], trim[1], trim[2], 1f, 1f)
        }
        for (x in floatArrayOf(-3.95f, 3.95f)) {
            draw(cube, x, 0.055f, 0f, 0.045f, 0.055f, 3.52f, trim[0], trim[1], trim[2], 1f, 1f)
        }
        // Stone/tile panels remain visible around the central carpet.
        val tileColors = if (stoneFloor) floatArrayOf(0.55f, 0.49f, 0.39f) else floatArrayOf(0.34f, 0.19f, 0.12f)
        for (side in PAIR_SIGNS) {
            for (z in floatArrayOf(-2.95f, -2.15f, -1.35f, 1.35f, 2.15f, 2.95f)) {
                draw(cube, side * 3.30f, 0.012f, z, 0.34f, 0.012f, 0.34f,
                    tileColors[0], tileColors[1], tileColors[2], 1f, if (stoneFloor) 6f else 2f)
                draw(cube, side * 3.30f, 0.027f, z, 0.19f, 0.008f, 0.19f,
                    trim[0], trim[1], trim[2], 1f, 1f)
            }
        }
        // Framed wall panels and a continuous dado rail on both side walls.
        for (side in PAIR_SIGNS) {
            draw(cube, side * 4.005f, 1.05f, 0f, 0.045f, 0.045f, 3.65f,
                trim[0], trim[1], trim[2], 1f, 1f)
            for (z in floatArrayOf(-2.65f, -1.35f, 0f, 1.35f, 2.65f)) {
                draw(cube, side * 4.005f, 2.55f, z, 0.045f, 0.82f, 0.42f,
                    if (timberHouse) 0.29f else 0.10f,
                    if (timberHouse) 0.14f else 0.31f,
                    if (timberHouse) 0.075f else 0.29f, 1f, 3f)
                draw(cube, side * 3.955f, 2.55f, z, 0.025f, 0.69f, 0.31f,
                    if (scene == 1 || scene == 6) 0.10f else 0.55f,
                    if (scene == 1 || scene == 6) 0.40f else 0.34f,
                    if (scene == 1 || scene == 6) 0.38f else 0.17f, 1f, 5f)
            }
        }
        // Exposed ceiling joists and layered cornice: visible from the open-room camera.
        draw(cube, 0f, 4.48f, -1.65f, 4.05f, 0.10f, 0.12f, trim[0], trim[1], trim[2], 1f, 1f)
        draw(cube, 0f, 4.48f, 1.65f, 4.05f, 0.10f, 0.12f, trim[0], trim[1], trim[2], 1f, 1f)
        for (x in floatArrayOf(-3.2f, -1.6f, 0f, 1.6f, 3.2f)) {
            draw(cube, x, 4.38f, 0f, 0.055f, 0.12f, 3.30f, trim[0], trim[1], trim[2], 1f, 1f)
        }
    }

    private fun drawLantern(x: Float, z: Float, glow: Float) {
        // Ceiling hook and chain.
        draw(lanternChain, x, 3.86f, z, 1f, 1f, 1f,
            0.72f, 0.51f, 0.22f, 1f, 1f)
        draw(lanternRib, x, 3.58f, z, 1f, 1f, 1f,
            0.83f, 0.65f, 0.32f, 1f, 1f)
        // Faceted lantern body with a turquoise/amber glass core.
        draw(lanternBody, x, 3.18f, z, 1f, 1f, 1f,
            0.055f * glow, 0.31f * glow, 0.28f * glow, 1f)
        draw(lanternCap, x, 3.55f, z, 1f, 1f, 1f,
            0.78f, 0.57f, 0.25f, 1f, 1f)
        draw(lanternCap, x, 2.81f, z, 1f, 1f, 1f,
            0.78f, 0.57f, 0.25f, 1f, 1f)
        // Fine brass ribs around the eight-sided glass.
        for (i in 0 until 8) {
            val a = (2.0 * Math.PI * i / 8.0).toFloat()
            val px = x + kotlin.math.cos(a) * 0.285f
            val pz = z + kotlin.math.sin(a) * 0.285f
            draw(cube, px, 3.18f, pz, 0.025f, 0.34f, 0.025f,
                0.91f, 0.72f, 0.39f, 1f, 1f)
        }
        draw(lanternFinial, x, 2.67f, z, 1f, 1f, 1f,
            0.78f, 0.55f, 0.24f, 1f, 1f)
    }

    private fun drawChair(x: Float, z: Float, faceZ: Float, faceX: Float) {
        val side = faceX != 0f
        val seatX = if (side) 0.78f else 0.66f
        val seatZ = if (side) 0.66f else 0.78f
        draw(cube, x, 0.68f, z, seatX, 0.11f, seatZ, 0.24f, 0.075f, 0.045f, 1f)
        draw(cube, x, 0.80f, z, seatX * 0.91f, 0.055f, seatZ * 0.91f, 0.40f, 0.075f, 0.10f, 1f, 3f)
        for (sx in PAIR_SIGNS) for (sz in PAIR_SIGNS) {
            draw(cube, x + sx * (seatX * 0.78f), 0.34f, z + sz * (seatZ * 0.78f),
                0.075f, 0.34f, 0.075f, 0.19f, 0.06f, 0.035f, 1f)
        }
        val backX = x + faceX * (seatX + 0.045f)
        val backZ = z + faceZ * (seatZ + 0.045f)
        val backWidth = if (side) 0.09f else seatX
        val backDepth = if (side) seatZ else 0.09f
        draw(cube, backX, 1.28f, backZ, backWidth, 0.62f, backDepth,
            0.22f, 0.065f, 0.035f, 1f)
        draw(cube, backX, 1.27f, backZ - faceZ * 0.055f - faceX * 0.055f,
            if (side) 0.045f else seatX * 0.76f, 0.43f,
            if (side) seatZ * 0.76f else 0.045f, 0.48f, 0.085f, 0.11f, 1f)
        for (edge in PAIR_SIGNS) {
            val postX = backX + if (side) 0f else edge * seatX * 0.88f
            val postZ = backZ + if (side) edge * seatZ * 0.88f else 0f
            draw(cube, postX, 1.30f, postZ, 0.075f, 0.72f, 0.075f,
                0.67f, 0.43f, 0.16f, 1f)
            draw(cube, postX, 1.98f, postZ, 0.12f, 0.10f, 0.12f,
                0.76f, 0.55f, 0.23f, 1f)
        }
    }

    private fun draw(mesh: Mesh, x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float,
                     r: Float, g: Float, b: Float, a: Float, material: Float = 0f) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        // Reuse frame matrices: avoid per-object heap allocation and GC pauses during rendering.
        Matrix.multiplyMM(modelView, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, modelView, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelHandle, 1, false, model, 0)
        if (Matrix.invertM(normalMatrix, 0, model, 0)) {
            Matrix.transposeM(normalMatrix, 0, normalMatrix, 0)
            GLES20.glUniformMatrix4fv(normalMatrixHandle, 1, false, normalMatrix, 0)
        }
        GLES20.glUniform4f(colorHandle, r, g, b, a)
        GLES20.glUniform1f(materialHandle, material)
        mesh.positions.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 0, mesh.positions)
        GLES20.glEnableVertexAttribArray(positionHandle)
        mesh.normals.position(0)
        GLES20.glVertexAttribPointer(normalHandle, 3, GLES20.GL_FLOAT, false, 0, mesh.normals)
        GLES20.glEnableVertexAttribArray(normalHandle)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.count)
    }

    private fun linkProgram(vertex: String, fragment: String): Int {
        fun shader(type: Int, source: String): Int {
            val id = GLES20.glCreateShader(type)
            GLES20.glShaderSource(id, source)
            GLES20.glCompileShader(id)
            val compileStatus = IntArray(1)
            GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
            check(compileStatus[0] == 1) { GLES20.glGetShaderInfoLog(id) }
            return id
        }
        val v = shader(GLES20.GL_VERTEX_SHADER, vertex)
        val f = shader(GLES20.GL_FRAGMENT_SHADER, fragment)
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, v); GLES20.glAttachShader(it, f); GLES20.glLinkProgram(it)
            val status = IntArray(1)
            GLES20.glGetProgramiv(it, GLES20.GL_LINK_STATUS, status, 0)
            check(status[0] == 1) { GLES20.glGetProgramInfoLog(it) }
        }
    }

    private fun makeArchBand(outerRadius: Float, innerRadius: Float, halfDepth: Float, segments: Int): Mesh {
        val positions = ArrayList<Float>()
        val normals = ArrayList<Float>()
        fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
            positions.add(x); positions.add(y); positions.add(z)
            normals.add(nx); normals.add(ny); normals.add(nz)
        }
        // Curved crown: front and rear surfaces, plus the outer and inner curved walls.
        for (i in 0 until segments) {
            val a0 = Math.PI * i / segments
            val a1 = Math.PI * (i + 1) / segments
            val o0x = (kotlin.math.cos(a0) * outerRadius).toFloat()
            val o0y = (kotlin.math.sin(a0) * outerRadius).toFloat()
            val o1x = (kotlin.math.cos(a1) * outerRadius).toFloat()
            val o1y = (kotlin.math.sin(a1) * outerRadius).toFloat()
            val i0x = (kotlin.math.cos(a0) * innerRadius).toFloat()
            val i0y = (kotlin.math.sin(a0) * innerRadius).toFloat()
            val i1x = (kotlin.math.cos(a1) * innerRadius).toFloat()
            val i1y = (kotlin.math.sin(a1) * innerRadius).toFloat()
            // Front face.
            vertex(o0x,o0y,halfDepth,0f,0f,1f); vertex(i1x,i1y,halfDepth,0f,0f,1f); vertex(i0x,i0y,halfDepth,0f,0f,1f)
            vertex(o0x,o0y,halfDepth,0f,0f,1f); vertex(o1x,o1y,halfDepth,0f,0f,1f); vertex(i1x,i1y,halfDepth,0f,0f,1f)
            // Back face.
            vertex(o0x,o0y,-halfDepth,0f,0f,-1f); vertex(i0x,i0y,-halfDepth,0f,0f,-1f); vertex(i1x,i1y,-halfDepth,0f,0f,-1f)
            vertex(o0x,o0y,-halfDepth,0f,0f,-1f); vertex(i1x,i1y,-halfDepth,0f,0f,-1f); vertex(o1x,o1y,-halfDepth,0f,0f,-1f)
            // Extruded outer curved wall.
            val nx0 = kotlin.math.cos(a0).toFloat(); val ny0 = kotlin.math.sin(a0).toFloat()
            val nx1 = kotlin.math.cos(a1).toFloat(); val ny1 = kotlin.math.sin(a1).toFloat()
            vertex(o0x,o0y,-halfDepth,nx0,ny0,0f); vertex(o1x,o1y,-halfDepth,nx1,ny1,0f); vertex(o1x,o1y,halfDepth,nx1,ny1,0f)
            vertex(o0x,o0y,-halfDepth,nx0,ny0,0f); vertex(o1x,o1y,halfDepth,nx1,ny1,0f); vertex(o0x,o0y,halfDepth,nx0,ny0,0f)
        }
        return mesh(positions, normals)
    }

    private fun makeCube(): Mesh {
        val faces = arrayOf(
            floatArrayOf(0f,0f,1f, -1f,-1f,1f, 1f,-1f,1f, 1f,1f,1f, -1f,1f,1f),
            floatArrayOf(0f,0f,-1f, 1f,-1f,-1f, -1f,-1f,-1f, -1f,1f,-1f, 1f,1f,-1f),
            floatArrayOf(1f,0f,0f, 1f,-1f,1f, 1f,-1f,-1f, 1f,1f,-1f, 1f,1f,1f),
            floatArrayOf(-1f,0f,0f, -1f,-1f,-1f, -1f,-1f,1f, -1f,1f,1f, -1f,1f,-1f),
            floatArrayOf(0f,1f,0f, -1f,1f,1f, 1f,1f,1f, 1f,1f,-1f, -1f,1f,-1f),
            floatArrayOf(0f,-1f,0f, -1f,-1f,-1f, 1f,-1f,-1f, 1f,-1f,1f, -1f,-1f,1f)
        )
        val pos = ArrayList<Float>(); val nor = ArrayList<Float>()
        for (face in faces) {
            val n = face.copyOfRange(0,3)
            val v = face.copyOfRange(3,15)
            val ids = intArrayOf(0,1,2,0,2,3)
            for (id in ids) { repeat(3) { k -> pos.add(v[id*3+k]); nor.add(n[k]) } }
        }
        return mesh(pos, nor)
    }

    private fun makeCylinder(radius: Float, halfHeight: Float, segments: Int): Mesh {
        val pos = ArrayList<Float>(); val nor = ArrayList<Float>()
        for (i in 0 until segments) {
            val a0 = (2.0 * Math.PI * i / segments).toFloat()
            val a1 = (2.0 * Math.PI * (i+1) / segments).toFloat()
            val x0 = kotlin.math.cos(a0); val z0 = kotlin.math.sin(a0)
            val x1 = kotlin.math.cos(a1); val z1 = kotlin.math.sin(a1)
            addVertex(pos,nor,0f,halfHeight,0f,0f,1f,0f)
            addVertex(pos,nor,x0*radius,halfHeight,z0*radius,0f,1f,0f)
            addVertex(pos,nor,x1*radius,halfHeight,z1*radius,0f,1f,0f)
            addVertex(pos,nor,x0*radius,-halfHeight,z0*radius,x0,0f,z0)
            addVertex(pos,nor,x1*radius,-halfHeight,z1*radius,x1,0f,z1)
            addVertex(pos,nor,x1*radius,halfHeight,z1*radius,x1,0f,z1)
            addVertex(pos,nor,x0*radius,-halfHeight,z0*radius,x0,0f,z0)
            addVertex(pos,nor,x1*radius,halfHeight,z1*radius,x1,0f,z1)
            addVertex(pos,nor,x0*radius,halfHeight,z0*radius,x0,0f,z0)
        }
        return mesh(pos,nor)
    }

    private fun addVertex(p: MutableList<Float>, n: MutableList<Float>, x: Float,y: Float,z: Float,nx: Float,ny: Float,nz: Float) {
        p.add(x); p.add(y); p.add(z); n.add(nx); n.add(ny); n.add(nz)
    }
    private fun mesh(p: List<Float>, n: List<Float>): Mesh {
        fun buffer(values: List<Float>): FloatBuffer = ByteBuffer.allocateDirect(values.size*4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(values.toFloatArray()); position(0) }
        return Mesh(buffer(p), buffer(n), p.size/3)
    }
    private data class Mesh(val positions: FloatBuffer, val normals: FloatBuffer, val count: Int)
}
