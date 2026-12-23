#include <jni.h>
#include <GLES2/gl2.h>
#include <algorithm>
#include <cmath>
#include <string>
#include <memory>
extern "C" {
#include "lua.h"
#include "lauxlib.h"
#include "lualib.h"
#include "luajit.h"
}
namespace {
void error(JNIEnv* env, const char* message) {
    auto type = env->FindClass("java/lang/IllegalStateException");
    if (type) env->ThrowNew(type, message);
}
bool load(JNIEnv* env, lua_State* L, jbyteArray bytes, const char* name) {
    if (!bytes) { error(env, "Missing Lua asset"); return false; }
    auto size = env->GetArrayLength(bytes);
    auto* raw = env->GetByteArrayElements(bytes, nullptr);
    if (!raw) return false;
    int status = luaL_loadbuffer(L, reinterpret_cast<const char*>(raw), size, name);
    env->ReleaseByteArrayElements(bytes, raw, JNI_ABORT);
    if (status == 0) status = lua_pcall(L, 0, 0, 0);
    if (status != 0) {
        const char* message = lua_tostring(L, -1);
        error(env, message ? message : "Lua error");
        return false;
    }
    return true;
}
void rect(int x, int y, int w, int h, float r, float g, float b) {
    if(w <= 0 || h <= 0) return;
    glScissor(x,y,w,h);
    glClearColor(r,g,b,1);
    glClear(GL_COLOR_BUFFER_BIT);
}
}
extern "C" JNIEXPORT jdouble JNICALL
Java_it_germypan_pobandroid_MainActivity_evaluate(JNIEnv* env, jclass, jbyteArray upstream, jbyteArray adapter, jdouble base, jdouble inc, jdouble more) {
    if (!std::isfinite(base) || !std::isfinite(inc) || !std::isfinite(more)) { error(env, "Invalid input"); return 0; }
    std::unique_ptr<lua_State, decltype(&lua_close)> L(luaL_newstate(), lua_close);
    if (!L) { error(env,"Cannot allocate Lua state"); return 0; }
    luaL_openlibs(L.get());
    // Start in interpreter mode; JIT execution on Android is a later milestone.
    luaJIT_setmode(L.get(), 0, LUAJIT_MODE_ENGINE | LUAJIT_MODE_OFF);
    if(!load(env,L.get(),upstream,"@CalcTools.lua") || !load(env,L.get(),adapter,"@bridge.lua")) return 0;
    lua_getglobal(L.get(),"evaluateFixture");
    lua_pushnumber(L.get(),base); lua_pushnumber(L.get(),inc); lua_pushnumber(L.get(),more);
    if(lua_pcall(L.get(),3,1,0) != 0) {
        auto msg=lua_tostring(L.get(),-1); error(env,msg?msg:"Calculation failed"); return 0;
    }
    if(!lua_isnumber(L.get(),-1)) { error(env,"Lua did not return a number"); return 0; }
    return lua_tonumber(L.get(),-1);
}
extern "C" JNIEXPORT jstring JNICALL
Java_it_germypan_pobandroid_MainActivity_runtimeVersion(JNIEnv* env, jclass) {
    return env->NewStringUTF(LUAJIT_VERSION);
}
extern "C" JNIEXPORT void JNICALL
Java_it_germypan_pobandroid_MainActivity_drawBars(JNIEnv*, jclass, jint w, jint h, jdouble base, jdouble result) {
    glViewport(0,0,w,h);
    glDisable(GL_SCISSOR_TEST);
    glClearColor(.055f,.075f,.10f,1);
    glClear(GL_COLOR_BUFFER_BIT);
    if(w<8 || h<8 || !std::isfinite(result)) return;
    glEnable(GL_SCISSOR_TEST);
    const int pad=w/12, available=w-2*pad, barh=h/5;
    const double scale=std::max({base,result,1.0});
    rect(pad,h*3/5,available,barh,.15f,.19f,.24f);
    rect(pad,h*3/5,int(available*std::clamp(base/scale,0.0,1.0)),barh,.37f,.49f,.65f);
    rect(pad,h/5,available,barh,.15f,.19f,.24f);
    rect(pad,h/5,int(available*std::clamp(result/scale,0.0,1.0)),barh,.26f,.75f,.63f);
    glDisable(GL_SCISSOR_TEST);
}

#include "engine.h"
#include <mutex>
namespace {
std::mutex engineMutex;
Engine fullEngine;
std::string bytes(JNIEnv* env,jbyteArray val) {
    if(!val) return {};
    std::string s(size_t(env->GetArrayLength(val)), '\0');
    if(!s.empty()) env->GetByteArrayRegion(val,0,s.size(),reinterpret_cast<jbyte*>(s.data()));
    return s;
}
}
extern "C" JNIEXPORT void JNICALL
Java_it_germypan_pobandroid_MainActivity_initEngine(JNIEnv* env,jclass,jbyteArray root) {
    std::lock_guard<std::mutex> guard(engineMutex);
    try {fullEngine.init(bytes(env,root));} catch(const std::exception& e){error(env,e.what());}
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_it_germypan_pobandroid_MainActivity_requestEngine(JNIEnv* env,jclass,jbyteArray op,jbyteArray input) {
    std::lock_guard<std::mutex> guard(engineMutex);
    try {
        auto r=fullEngine.request(bytes(env,op),bytes(env,input));
        auto a=env->NewByteArray(r.size());
        if(a)env->SetByteArrayRegion(a,0,r.size(),reinterpret_cast<const jbyte*>(r.data()));
        return a;
    } catch(const std::exception& e){error(env,e.what());return nullptr;}
}
