package gd.rf.kongzhongtitian.BusGame.gfx;

import static org.lwjgl.opengl.GL20.GL_COMPILE_STATUS;
import static org.lwjgl.opengl.GL20.GL_FRAGMENT_SHADER;
import static org.lwjgl.opengl.GL20.GL_LINK_STATUS;
import static org.lwjgl.opengl.GL20.GL_VERTEX_SHADER;
import static org.lwjgl.opengl.GL20.glAttachShader;
import static org.lwjgl.opengl.GL20.glCompileShader;
import static org.lwjgl.opengl.GL20.glCreateProgram;
import static org.lwjgl.opengl.GL20.glCreateShader;
import static org.lwjgl.opengl.GL20.glDeleteProgram;
import static org.lwjgl.opengl.GL20.glDeleteShader;
import static org.lwjgl.opengl.GL20.glDetachShader;
import static org.lwjgl.opengl.GL20.glGetProgramInfoLog;
import static org.lwjgl.opengl.GL20.glGetProgrami;
import static org.lwjgl.opengl.GL20.glGetShaderInfoLog;
import static org.lwjgl.opengl.GL20.glGetShaderi;
import static org.lwjgl.opengl.GL20.glGetUniformLocation;
import static org.lwjgl.opengl.GL20.glLinkProgram;
import static org.lwjgl.opengl.GL20.glShaderSource;
import static org.lwjgl.opengl.GL20.glUniform1i;
import static org.lwjgl.opengl.GL20.glUniform2f;
import static org.lwjgl.opengl.GL20.glUseProgram;

/**

极简着色器封装。
*/
public class Shader {

private final int programId;

public Shader(String vertexSource, String fragmentSource) {
int vertexShader = compile(vertexSource, GL_VERTEX_SHADER);
int fragmentShader = compile(fragmentSource, GL_FRAGMENT_SHADER);

programId = glCreateProgram();
glAttachShader(programId, vertexShader);
glAttachShader(programId, fragmentShader);
glLinkProgram(programId);

if (glGetProgrami(programId, GL_LINK_STATUS) == 0) {
String log = glGetProgramInfoLog(programId);
glDeleteProgram(programId);
throw new IllegalStateException("着色器链接失败: " + log);
}

glDetachShader(programId, vertexShader);
glDetachShader(programId, fragmentShader);
glDeleteShader(vertexShader);
glDeleteShader(fragmentShader);
}

private static int compile(String source, int type) {
int shaderId = glCreateShader(type);
glShaderSource(shaderId, source);
glCompileShader(shaderId);
if (glGetShaderi(shaderId, GL_COMPILE_STATUS) == 0) {
String log = glGetShaderInfoLog(shaderId);
glDeleteShader(shaderId);
throw new IllegalStateException("着色器编译失败: " + log);
}
return shaderId;
}

public void bind() {
glUseProgram(programId);
}

public void unbind() {
glUseProgram(0);
}

public void setUniform2f(String name, float x, float y) {
int location = glGetUniformLocation(programId, name);
if (location >= 0) {
glUniform2f(location, x, y);
}
}

public void setUniform1i(String name, int value) {
int location = glGetUniformLocation(programId, name);
if (location >= 0) {
glUniform1i(location, value);
}
}

public void dispose() {
glDeleteProgram(programId);
}
}