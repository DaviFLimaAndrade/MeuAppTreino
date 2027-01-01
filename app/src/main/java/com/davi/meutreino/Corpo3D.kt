package com.davi.meutreino

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.opengles.GL10
import kotlin.math.atan
import kotlin.math.max

/** Ordem dos grupos nos arquivos corpo*.bin (0 = pele, 11 = roupa, 12 = cabelo). */
val GRUPOS_3D = listOf(
    "", "Peito", "Costas", "Ombros", "Bíceps", "Tríceps",
    "Quadríceps", "Posterior", "Glúteos", "Panturrilha", "Abdômen", "", "",
)

/** Boneco 3D: arraste para os lados para girar. Só redesenha quando algo muda. */
@SuppressLint("ViewConstructor")
class Corpo3DView(context: Context) : GLSurfaceView(context) {
    private val desenho = CorpoRenderer(context.applicationContext)
    private var xAnterior = 0f
    private var giro: ValueAnimator? = null

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(ConfigSuave())
        setRenderer(desenho)
        renderMode = RENDERMODE_WHEN_DIRTY
        contentDescription = "Corpo em 3D com os músculos coloridos pela carga. Arraste para girar."
    }

    /** cores: 13 cores RGB em sequência, na ordem de [GRUPOS_3D]; fundo: RGB. */
    fun pintar(cores: FloatArray, fundo: FloatArray) {
        if (cores.contentEquals(desenho.cores) && fundo.contentEquals(desenho.fundo)) return
        desenho.cores = cores
        desenho.fundo = fundo
        requestRender()
    }

    /** Troca o modelo (R.raw.corpo ou R.raw.corpo_mulher). */
    fun mostrar(arquivo: Int) {
        if (desenho.arquivo == arquivo) return
        desenho.arquivo = arquivo
        requestRender()
    }

    /** Gira até [graus] (0 = frente, 180 = costas) pelo caminho mais curto. */
    fun virarPara(graus: Float) {
        giro?.cancel()
        val de = desenho.angulo
        val ate = de + (((graus - de) % 360f) + 540f) % 360f - 180f
        giro = ValueAnimator.ofFloat(de, ate).apply {
            duration = 500
            addUpdateListener { desenho.angulo = it.animatedValue as Float; requestRender() }
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                giro?.cancel()
                xAnterior = e.x
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                desenho.angulo += (e.x - xAnterior) / width.coerceAtLeast(1) * 220f
                xAnterior = e.x
                requestRender()
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        giro?.cancel()
        super.onDetachedFromWindow()
    }
}

/** Pede bordas suavizadas (MSAA 4x) e, se o aparelho não tiver, usa o modo comum. */
private class ConfigSuave : GLSurfaceView.EGLConfigChooser {
    override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
        val es3 = 0x40
        for (amostras in intArrayOf(4, 0)) {
            val pedido = intArrayOf(
                EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, es3,
                EGL10.EGL_SAMPLE_BUFFERS, if (amostras > 0) 1 else 0, EGL10.EGL_SAMPLES, amostras,
                EGL10.EGL_NONE,
            )
            val achados = arrayOfNulls<EGLConfig>(1)
            val n = IntArray(1)
            if (egl.eglChooseConfig(display, pedido, achados, 1, n) && n[0] > 0) return achados[0]!!
        }
        error("Sem configuração OpenGL ES 3")
    }
}

private class CorpoRenderer(private val context: Context) : GLSurfaceView.Renderer {
    @Volatile var angulo = 0f
    @Volatile var cores = FloatArray(GRUPOS_3D.size * 3) { 0.7f }
    @Volatile var fundo = floatArrayOf(1f, 1f, 1f)

    @Volatile var arquivo = R.raw.corpo

    private var carregado = 0
    private val buffers = IntArray(2)
    private var programa = 0
    private var vao = 0
    private var indices = 0
    private val projecao = FloatArray(16)
    private val modelo = FloatArray(16)
    private val camera = FloatArray(16)
    private val mvp = FloatArray(16)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        programa = GLES30.glCreateProgram()
        for ((tipo, fonte) in listOf(GLES30.GL_VERTEX_SHADER to VERTICE, GLES30.GL_FRAGMENT_SHADER to PIXEL)) {
            val s = GLES30.glCreateShader(tipo)
            GLES30.glShaderSource(s, fonte)
            GLES30.glCompileShader(s)
            GLES30.glAttachShader(programa, s)
        }
        GLES30.glLinkProgram(programa)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(programa, GLES30.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "Shader: " + GLES30.glGetProgramInfoLog(programa) }

        // Contexto novo: o que havia na placa de vídeo se perdeu
        carregado = 0
        vao = 0
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    /** Manda o modelo escolhido para a placa de vídeo, no lugar do anterior. */
    private fun carregar(recurso: Int) {
        if (vao != 0) {
            GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
            GLES30.glDeleteBuffers(2, buffers, 0)
        }
        // Formato: nº de vértices, nº de índices, vértices (12 bytes) e índices (int)
        val bytes = context.resources.openRawResource(recurso).use { it.readBytes() }
        val dados = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes)
        val cabecalho = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val tamVertices = cabecalho.getInt(0) * PASSO
        indices = cabecalho.getInt(4)

        val ids = IntArray(1)
        GLES30.glGenVertexArrays(1, ids, 0)
        vao = ids[0]
        GLES30.glBindVertexArray(vao)
        GLES30.glGenBuffers(2, buffers, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, buffers[0])
        dados.position(8)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, tamVertices, dados, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffers[1])
        dados.position(8 + tamVertices)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices * 4, dados, GLES30.GL_STATIC_DRAW)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_SHORT, true, PASSO, 0)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_BYTE, true, PASSO, 6)
        GLES30.glVertexAttribIPointer(2, 1, GLES30.GL_UNSIGNED_BYTE, PASSO, 9)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_UNSIGNED_BYTE, true, PASSO, 10)
        for (i in 0..3) GLES30.glEnableVertexAttribArray(i)
        GLES30.glBindVertexArray(0)
        carregado = recurso
    }

    override fun onSurfaceChanged(gl: GL10?, largura: Int, altura: Int) {
        GLES30.glViewport(0, 0, largura, altura)
        val aspecto = largura / altura.coerceAtLeast(1).toFloat()
        // Cabe a altura toda e também a largura dos braços
        val meiaAltura = max(MEIA_ALTURA, MEIA_LARGURA / aspecto)
        val fov = Math.toDegrees(2.0 * atan(meiaAltura / DISTANCIA)).toFloat()
        Matrix.perspectiveM(projecao, 0, fov, aspecto, 1f, 10f)
        Matrix.setLookAtM(camera, 0, 0f, 0f, DISTANCIA, 0f, 0f, 0f, 0f, 1f, 0f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val pedido = arquivo
        if (carregado != pedido) carregar(pedido)
        val f = fundo
        GLES30.glClearColor(f[0], f[1], f[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        Matrix.setRotateM(modelo, 0, angulo, 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, camera, 0, modelo, 0)
        Matrix.multiplyMM(mvp, 0, projecao, 0, mvp.copyOf(), 0)
        GLES30.glUseProgram(programa)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(programa, "mvp"), 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(programa, "modelo"), 1, false, modelo, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(programa, "cores"), GRUPOS_3D.size, cores, 0)
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indices, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindVertexArray(0)
    }

    private companion object {
        const val PASSO = 12
        const val DISTANCIA = 5f
        const val MEIA_ALTURA = 0.95f
        const val MEIA_LARGURA = 0.68f
        const val VERTICE = """#version 300 es
            layout(location=0) in vec3 pos;
            layout(location=1) in vec3 normal;
            layout(location=2) in uint grupo;
            layout(location=3) in float sombra;
            uniform mat4 mvp; uniform mat4 modelo; uniform vec3 cores[13];
            out vec3 n; out vec3 cor;
            void main() {
                n = mat3(modelo) * normal;
                cor = cores[int(grupo)] * sombra;
                gl_Position = mvp * vec4(pos, 1.0);
            }"""
        const val PIXEL = """#version 300 es
            precision highp float;
            in vec3 n; in vec3 cor; out vec4 saida;
            void main() {
                vec3 N = normalize(n);
                vec3 L = normalize(vec3(0.35, 0.5, 0.8));
                float luz = 0.34 + 0.66 * max(dot(N, L), 0.0)
                    + 0.18 * max(dot(N, normalize(vec3(-0.8, 0.2, 0.3))), 0.0);
                float brilho = 0.16 * pow(max(dot(N, normalize(L + vec3(0.0, 0.0, 1.0))), 0.0), 24.0);
                saida = vec4(cor * luz + brilho, 1.0);
            }"""
    }
}

/** Índice do grupo em [GRUPOS_3D] -> cor RGB, para mandar ao shader. */
fun coresDoCorpo(pele: Int, roupa: Int, cabelo: Int, grupo: (String) -> Int): FloatArray {
    val cores = GRUPOS_3D.mapIndexed { i, g -> when (i) { 0 -> pele; 11 -> roupa; 12 -> cabelo; else -> grupo(g) } }
    return cores.flatMap { rgb(it).toList() }.toFloatArray()
}

fun rgb(c: Int): FloatArray = floatArrayOf((c shr 16 and 255) / 255f, (c shr 8 and 255) / 255f, (c and 255) / 255f)
