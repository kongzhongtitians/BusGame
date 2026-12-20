package gd.rf.kongzhongtitian.BusGame.gfx;

import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL11.GL_FLOAT;
import static org.lwjgl.opengl.GL11.GL_LINEAR;
import static org.lwjgl.opengl.GL11.GL_NEAREST;
import static org.lwjgl.opengl.GL11.GL_RGBA;
import static org.lwjgl.opengl.GL11.GL_RGBA8;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_2D;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER;
import static org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER;
import static org.lwjgl.opengl.GL11.GL_TRIANGLES;
import static org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE;
import static org.lwjgl.opengl.GL11.glBindTexture;
import static org.lwjgl.opengl.GL11.glDeleteTextures;
import static org.lwjgl.opengl.GL11.glDrawArrays;
import static org.lwjgl.opengl.GL11.glGenTextures;
import static org.lwjgl.opengl.GL11.glTexImage2D;
import static org.lwjgl.opengl.GL11.glTexParameteri;
import static org.lwjgl.opengl.GL13.GL_TEXTURE0;
import static org.lwjgl.opengl.GL13.glActiveTexture;
import static org.lwjgl.opengl.GL15.GL_ARRAY_BUFFER;
import static org.lwjgl.opengl.GL15.GL_DYNAMIC_DRAW;
import static org.lwjgl.opengl.GL15.glBindBuffer;
import static org.lwjgl.opengl.GL15.glBufferData;
import static org.lwjgl.opengl.GL15.glBufferSubData;
import static org.lwjgl.opengl.GL15.glDeleteBuffers;
import static org.lwjgl.opengl.GL15.glGenBuffers;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glDeleteVertexArrays;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;

/**
 * 2D 批处理渲染器，支持纯色矩形、纹理矩形与任意四顶点四边形。
 * 坐标系：原点在左上角，x 向右，y 向下，单位是像素。
 * 内部按纹理分组，切换纹理时 flush 一批。
 */
public class Renderer {

    private static final int FLOATS_PER_VERTEX = 8;
    private static final int INITIAL_VERTICES = 16384;

    private static final String VERTEX_SHADER = """
            #version 330 core
            layout (location = 0) in vec2 aPos;
            layout (location = 1) in vec2 aUV;
            layout (location = 2) in vec4 aColor;
            uniform vec2 uScreenSize;
            out vec2 vUV;
            out vec4 vColor;
            void main() {
                vec2 ndc = vec2(aPos.x / uScreenSize.x * 2.0 - 1.0,
                                1.0 - aPos.y / uScreenSize.y * 2.0);
                gl_Position = vec4(ndc, 0.0, 1.0);
                vUV = aUV;
                vColor = aColor;
            }
            """;

    private static final String FRAGMENT_SHADER = """
            #version 330 core
            in vec2 vUV;
            in vec4 vColor;
            uniform sampler2D uTexture;
            out vec4 FragColor;
            void main() {
                FragColor = texture(uTexture, vUV) * vColor;
            }
            """;

    private final Shader shader;
    private final int vao;
    private final int vbo;
    private final int whiteTexture;

    private float[] vertices = new float[INITIAL_VERTICES * FLOATS_PER_VERTEX];
    private int vertexCount;
    private int screenWidth;
    private int screenHeight;
    private int currentTexture = -1;

    public Renderer(int screenWidth, int screenHeight) {
        this.screenWidth = Math.max(screenWidth, 1);
        this.screenHeight = Math.max(screenHeight, 1);

        shader = new Shader(VERTEX_SHADER, FRAGMENT_SHADER);

        vao = glGenVertexArrays();
        vbo = glGenBuffers();

        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER,
                (long) INITIAL_VERTICES * FLOATS_PER_VERTEX * Float.BYTES,
                GL_DYNAMIC_DRAW);

        int stride = FLOATS_PER_VERTEX * Float.BYTES;
        glVertexAttribPointer(0, 2, GL_FLOAT, false, stride, 0L);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 2, GL_FLOAT, false, stride, 2L * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 4, GL_FLOAT, false, stride, 4L * Float.BYTES);
        glEnableVertexAttribArray(2);

        glBindVertexArray(0);
        glBindBuffer(GL_ARRAY_BUFFER, 0);

        whiteTexture = createWhiteTexture();
    }

    private static int createWhiteTexture() {
        int id = glGenTextures();
        glBindTexture(GL_TEXTURE_2D, id);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        ByteBuffer buffer = MemoryUtil.memAlloc(4);
        try {
            buffer.put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF).put((byte) 0xFF);
            buffer.flip();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1, 1, 0,
                    GL_RGBA, GL_UNSIGNED_BYTE, buffer);
        } finally {
            MemoryUtil.memFree(buffer);
        }
        glBindTexture(GL_TEXTURE_2D, 0);
        return id;
    }

    public void setScreenSize(int width, int height) {
        this.screenWidth = Math.max(width, 1);
        this.screenHeight = Math.max(height, 1);
    }

    public int getScreenWidth() {
        return screenWidth;
    }

    public int getScreenHeight() {
        return screenHeight;
    }

    public void begin() {
        vertexCount = 0;
        currentTexture = -1;
    }

    /**
     * 添加一个实心矩形（内部使用 1x1 白色纹理）。
     */
    public void quad(float x, float y, float w, float h,
                     float r, float g, float b, float a) {
        quadTexture(whiteTexture, x, y, w, h, 0, 0, 1, 1, r, g, b, a);
    }

    /**
     * 添加一个带纹理的矩形。当纹理与上一批次不同时会 flush 已有的顶点。
     */
    public void quadTexture(int texId, float x, float y, float w, float h,
                            float u0, float v0, float u1, float v1,
                            float r, float g, float b, float a) {
        if (texId != currentTexture) {
            flush();
            currentTexture = texId;
        }
        ensureCapacity();
        int offset = vertexCount * FLOATS_PER_VERTEX;
        offset = put(offset, x, y, u0, v0, r, g, b, a);
        offset = put(offset, x + w, y, u1, v0, r, g, b, a);
        offset = put(offset, x + w, y + h, u1, v1, r, g, b, a);
        offset = put(offset, x, y, u0, v0, r, g, b, a);
        offset = put(offset, x + w, y + h, u1, v1, r, g, b, a);
        put(offset, x, y + h, u0, v1, r, g, b, a);
        vertexCount += 6;
    }

    /**
     * 添加一个任意四顶点纹理四边形。
     * 顶点顺序：(x0,y0) (x1,y1) (x2,y2) (x3,y3)，对应 UV (u0,v0) (u1,v0) (u1,v1) (u0,v1)。
     * 需要逆时针或顺时针一致即可。
     */
    public void quadTextureCorners(int texId,
                                   float x0, float y0, float x1, float y1,
                                   float x2, float y2, float x3, float y3,
                                   float u0, float v0, float u1, float v1,
                                   float r, float g, float b, float a) {
        if (texId != currentTexture) {
            flush();
            currentTexture = texId;
        }
        ensureCapacity();
        int offset = vertexCount * FLOATS_PER_VERTEX;
        offset = put(offset, x0, y0, u0, v0, r, g, b, a);
        offset = put(offset, x1, y1, u1, v0, r, g, b, a);
        offset = put(offset, x2, y2, u1, v1, r, g, b, a);
        offset = put(offset, x0, y0, u0, v0, r, g, b, a);
        offset = put(offset, x2, y2, u1, v1, r, g, b, a);
        put(offset, x3, y3, u0, v1, r, g, b, a);
        vertexCount += 6;
    }

    /**
     * 添加一条细线（用窄矩形模拟）。
     */
    public void line(float x1, float y1, float x2, float y2,
                     float thickness, float r, float g, float b, float a) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length <= 0.0001f) {
            return;
        }
        float nx = -dy / length * thickness * 0.5f;
        float ny = dx / length * thickness * 0.5f;

        if (whiteTexture != currentTexture) {
            flush();
            currentTexture = whiteTexture;
        }
        ensureCapacity();
        int offset = vertexCount * FLOATS_PER_VERTEX;
        offset = put(offset, x1 + nx, y1 + ny, 0, 0, r, g, b, a);
        offset = put(offset, x2 + nx, y2 + ny, 0, 0, r, g, b, a);
        offset = put(offset, x2 - nx, y2 - ny, 0, 0, r, g, b, a);
        offset = put(offset, x1 + nx, y1 + ny, 0, 0, r, g, b, a);
        offset = put(offset, x2 - nx, y2 - ny, 0, 0, r, g, b, a);
        put(offset, x1 - nx, y1 - ny, 0, 0, r, g, b, a);
        vertexCount += 6;
    }

    public void end() {
        flush();
    }

    private void ensureCapacity() {
        if (vertexCount + 6 > vertices.length / FLOATS_PER_VERTEX) {
            flush();
            grow();
        }
    }

    private void flush() {
        if (vertexCount == 0 || currentTexture <= 0) {
            vertexCount = 0;
            return;
        }

        int floatCount = vertexCount * FLOATS_PER_VERTEX;
        FloatBuffer data = MemoryUtil.memAllocFloat(floatCount);
        try {
            data.put(vertices, 0, floatCount);
            data.flip();

            shader.bind();
            shader.setUniform2f("uScreenSize", screenWidth, screenHeight);
            shader.setUniform1i("uTexture", 0);

            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, currentTexture);

            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, (long) floatCount * Float.BYTES, GL_DYNAMIC_DRAW);
            glBufferSubData(GL_ARRAY_BUFFER, 0L, data);
            glDrawArrays(GL_TRIANGLES, 0, vertexCount);
            glBindBuffer(GL_ARRAY_BUFFER, 0);
            glBindVertexArray(0);

            shader.unbind();
            glBindTexture(GL_TEXTURE_2D, 0);
        } finally {
            MemoryUtil.memFree(data);
        }
        vertexCount = 0;
    }

    private int put(int offset, float x, float y, float u, float v,
                    float r, float g, float b, float a) {
        vertices[offset] = x;
        vertices[offset + 1] = y;
        vertices[offset + 2] = u;
        vertices[offset + 3] = v;
        vertices[offset + 4] = r;
        vertices[offset + 5] = g;
        vertices[offset + 6] = b;
        vertices[offset + 7] = a;
        return offset + FLOATS_PER_VERTEX;
    }

    private void grow() {
        float[] larger = new float[vertices.length * 2];
        System.arraycopy(vertices, 0, larger, 0, vertices.length);
        vertices = larger;
    }

    public void dispose() {
        shader.dispose();
        glDeleteTextures(whiteTexture);
        glDeleteBuffers(vbo);
        glDeleteVertexArrays(vao);
    }
}