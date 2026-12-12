package ir.hokm.irani

import android.app.Activity
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Real perspective 3D room prototype rendered with OpenGL ES 2.0. */
class ThreeDimensionalRoomActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val renderer = IranianRoomRenderer()
        var previousX = 0f
        var previousY = 0f
        val gl = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { previousX = event.x; previousY = event.y; true }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaX = event.x - previousX
                        val deltaY = event.y - previousY
                        previousX = event.x
                        previousY = event.y
                        queueEvent { renderer.rotateCamera(deltaX, deltaY) }
                        true
                    }
                    else -> true
                }
            }
        }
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

private class IranianRoomRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var positionHandle = 0
    private var normalHandle = 0
    private var colorHandle = 0
    private var materialHandle = 0
    private var mvpHandle = 0
    private var modelHandle = 0
    private var normalMatrixHandle = 0
    private var cameraPositionHandle = 0
    private val projection = FloatArray(16)
    @Volatile private var cameraAngle = 0f
    @Volatile private var cameraElevation = 0.18f

    fun rotateCamera(deltaX: Float, deltaY: Float) {
        cameraAngle += deltaX * 0.006f
        cameraElevation = (cameraElevation - deltaY * 0.0035f).coerceIn(-0.12f, 0.72f)
    }
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private val normalMatrix = FloatArray(16)
    private lateinit var cube: Mesh
    private lateinit var tableTop: Mesh
    private lateinit var tableRim: Mesh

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
            varying vec3 vNormal;
            varying vec3 vWorldPosition;
            void main() {
                vec3 n = normalize(vNormal);
                vec3 lightDir = normalize(vec3(-0.35, 0.85, 0.55));
                vec3 viewDir = normalize(uCameraPosition - vWorldPosition);
                vec3 halfDir = normalize(lightDir + viewDir);
                float diffuse = max(dot(n, lightDir), 0.0);
                float specular = pow(max(dot(n, halfDir), 0.0), 36.0);
                float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);
                vec3 baseColor = uColor.rgb;
                if (uMaterial > 0.5 && uMaterial < 1.5) {
                    float grain = sin(vWorldPosition.x * 31.0 + sin(vWorldPosition.z * 7.0) * 2.2);
                    float pores = sin(vWorldPosition.x * 113.0 + vWorldPosition.z * 19.0) * 0.035;
                    float wood = 0.94 + 0.045 * grain + pores;
                    baseColor *= wood;
                } else if (uMaterial > 1.5 && uMaterial < 2.5) {
                    vec2 tile = abs(fract(vWorldPosition.xz * 3.2) - 0.5);
                    float motif = smoothstep(0.39, 0.46, max(tile.x, tile.y));
                    float medallion = 0.5 + 0.5 * sin(vWorldPosition.x * 8.0) * sin(vWorldPosition.z * 8.0);
                    baseColor *= mix(0.88, 1.12, max(motif, medallion * 0.18));
                }
                vec3 litColor = baseColor * (0.34 + 0.66 * diffuse)
                    + vec3(0.20, 0.16, 0.11) * specular
                    + uColor.rgb * 0.055 * rim;
                // Convert linear lighting to display space for more natural contrast.
                vec3 displayColor = pow(max(litColor, vec3(0.0)), vec3(1.0 / 2.2));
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
        cube = makeCube()
        tableTop = makeCylinder(1f, 0.12f, 64)
        tableRim = makeCylinder(1.035f, 0.075f, 64)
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
        draw(cube, 0f, -0.18f, 0f, 8.5f, 0.18f, 8.5f, 0.48f, 0.19f, 0.12f, 1f, 1f) // polished timber floor
        draw(cube, 0f, 2.35f, -3.8f, 8.5f, 4.8f, 0.18f, 0.49f, 0.27f, 0.16f, 1f) // rear wall
        draw(cube, -4.1f, 2.25f, 0f, 0.18f, 4.5f, 8f, 0.57f, 0.36f, 0.23f, 1f)
        draw(cube, 4.1f, 2.25f, 0f, 0.18f, 4.5f, 8f, 0.57f, 0.36f, 0.23f, 1f)
        // Deep red Persian rug with a gold woven border.
        draw(cube, 0f, 0.025f, 0f, 3.8f, 0.035f, 4.6f, 0.39f, 0.075f, 0.09f, 1f, 2f)
        draw(cube, 0f, 0.047f, -2.18f, 3.55f, 0.012f, 0.035f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, 0f, 0.047f, 2.18f, 3.55f, 0.012f, 0.035f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, -1.82f, 0.047f, 0f, 0.035f, 0.012f, 2.15f, 0.82f, 0.62f, 0.31f, 1f)
        draw(cube, 1.82f, 0.047f, 0f, 0.035f, 0.012f, 2.15f, 0.82f, 0.62f, 0.31f, 1f)
        // Carved table pedestal and four feet.
        draw(cube, 0f, 0.55f, 0f, 0.28f, 0.55f, 0.28f, 0.25f, 0.095f, 0.055f, 1f)
        for (x in listOf(-0.92f, 0.92f)) for (z in listOf(-0.72f, 0.72f)) {
            draw(cube, x, 0.34f, z, 0.13f, 0.34f, 0.13f, 0.22f, 0.075f, 0.04f, 1f)
        }
        draw(tableRim, 0f, 1.13f, 0f, 1.9f, 1f, 1.38f, 0.72f, 0.40f, 0.17f, 1f)
        draw(tableTop, 0f, 1.205f, 0f, 1.84f, 1f, 1.32f, 0.34f, 0.12f, 0.065f, 1f, 1f)
        // Four traditional carved wooden chairs with upholstered burgundy seats.
        drawChair(0f, 2.65f, 1f, 0f)
        drawChair(0f, -2.65f, -1f, 0f)
        drawChair(2.65f, 0f, 0f, 1f)
        drawChair(-2.65f, 0f, 0f, -1f)
        // Gold inlay rings on the tabletop.
        draw(makeCylinder(0.98f, 0.012f, 64), 0f, 1.272f, 0f, 1.72f, 1f, 1.20f, 0.83f, 0.64f, 0.34f, 1f)
        // Traditional arched niche and colored stained-glass panels.
        draw(cube, 0f, 2.0f, -3.68f, 1.65f, 1.55f, 0.06f, 0.28f, 0.12f, 0.09f, 1f)
        for (i in 0..3) {
            draw(cube, -1.05f + i * 0.70f, 2.65f, -3.56f, 0.28f, 0.48f, 0.035f,
                if (i % 2 == 0) 0.12f else 0.46f, if (i % 2 == 0) 0.40f else 0.20f, 0.35f, 1f)
        }
    }

    private fun drawChair(x: Float, z: Float, faceZ: Float, faceX: Float) {
        val side = faceX != 0f
        val seatX = if (side) 0.78f else 0.66f
        val seatZ = if (side) 0.66f else 0.78f
        draw(cube, x, 0.68f, z, seatX, 0.11f, seatZ, 0.24f, 0.075f, 0.045f, 1f)
        draw(cube, x, 0.80f, z, seatX * 0.91f, 0.055f, seatZ * 0.91f, 0.40f, 0.075f, 0.10f, 1f)
        for (sx in listOf(-1f, 1f)) for (sz in listOf(-1f, 1f)) {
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
        for (edge in listOf(-1f, 1f)) {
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
        val mv = FloatArray(16)
        Matrix.multiplyMM(mv, 0, view, 0, model, 0)
        Matrix.multiplyMM(mvp, 0, projection, 0, mv, 0)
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
