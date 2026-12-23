#include "engine.h"
#include <chrono>
#include <stdexcept>
#include <vector>
#include <sys/stat.h>
#include <unistd.h>
#include <cerrno>
#include <cstring>
#include <zlib.h>
extern "C" {
#include "lua.h"
#include "lauxlib.h"
#include "lualib.h"
#include "luajit.h"
int luaopen_utf8(lua_State*);
}
namespace {
constexpr size_t LIMIT=16*1024*1024;
auto start=std::chrono::steady_clock::now();
int clockMs(lua_State* L) {
    auto t=std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now()-start).count();
    lua_pushnumber(L,double(t)); return 1;
}
int mkdirHost(lua_State* L) {
    const char* p=luaL_checkstring(L,1);
    if(mkdir(p,0700)==0 || errno==EEXIST) { lua_pushboolean(L,1); return 1; }
    lua_pushnil(L); lua_pushstring(L,strerror(errno)); return 2;
}
int zfail(lua_State* L,const char* err) { lua_pushnil(L); lua_pushstring(L,err); return 2; }
int deflateHost(lua_State* L) {
    size_t n; const char* input=luaL_checklstring(L,1,&n);
    if(n>LIMIT) return zfail(L,"XML too large");
    z_stream z{};
    if(deflateInit2(&z,Z_DEFAULT_COMPRESSION,Z_DEFLATED,lua_toboolean(L,2)?31:15,8,Z_DEFAULT_STRATEGY)!=Z_OK) return zfail(L,"zlib init failed");
    std::vector<unsigned char> out(deflateBound(&z,n));
    z.next_in=(Bytef*)input; z.avail_in=(uInt)n; z.next_out=out.data(); z.avail_out=(uInt)out.size();
    int rc=deflate(&z,Z_FINISH); size_t len=z.total_out; deflateEnd(&z);
    if(rc!=Z_STREAM_END) return zfail(L,"zlib compression failed");
    lua_pushlstring(L,(const char*)out.data(),len); return 1;
}
int inflateHost(lua_State* L) {
    size_t n; const char* input=luaL_checklstring(L,1,&n);
    if(n>LIMIT) return zfail(L,"Compressed build too large");
    z_stream z{};
    if(inflateInit2(&z,47)!=Z_OK) return zfail(L,"zlib init failed");
    z.next_in=(Bytef*)input; z.avail_in=(uInt)n;
    std::vector<unsigned char> out; unsigned char buf[32768]; int rc;
    do {
        z.next_out=buf; z.avail_out=sizeof buf;
        rc=inflate(&z,Z_NO_FLUSH);
        size_t used=sizeof buf-z.avail_out;
        if(out.size()+used>LIMIT){inflateEnd(&z);return zfail(L,"Decompressed build exceeds size limit");}
        out.insert(out.end(),buf,buf+used);
    } while(rc==Z_OK);
    bool good=rc==Z_STREAM_END && z.avail_in==0; inflateEnd(&z);
    if(!good) return zfail(L,"Invalid compressed PoB build");
    lua_pushlstring(L,(const char*)out.data(),out.size()); return 1;
}
void global(lua_State* L,const char* n,lua_CFunction f){lua_pushcfunction(L,f);lua_setglobal(L,n);}
std::runtime_error luaError(lua_State* L) {
    const char* msg=lua_tostring(L,-1);
    std::runtime_error err(msg?msg:"Lua runtime error");lua_pop(L,1);return err;
}
}
Engine::~Engine(){if(L) lua_close(L);}
void Engine::init(const std::string& path) {
    if(L){lua_close(L);L=nullptr;}
    if(chdir(path.c_str())!=0) throw std::runtime_error("Cannot access private engine directory");
    L=luaL_newstate();if(!L) throw std::runtime_error("Lua allocation failed");
    luaL_openlibs(L);
#ifdef __ANDROID__
    luaJIT_setmode(L,0,LUAJIT_MODE_ENGINE|LUAJIT_MODE_OFF);
#endif
    lua_getglobal(L,"package");lua_getfield(L,-1,"preload");lua_pushcfunction(L,luaopen_utf8);lua_setfield(L,-2,"lua-utf8");lua_pop(L,2);
    lua_pushlstring(L,path.data(),path.size());lua_setglobal(L,"HostRoot");
    global(L,"HostTime",clockMs);global(L,"HostMkdir",mkdirHost);global(L,"HostDeflate",deflateHost);global(L,"HostInflate",inflateHost);
    if(luaL_loadfile(L,"android_adapter.lua")||lua_pcall(L,0,0,0)) throw luaError(L);
}
std::string Engine::request(const std::string& op,const std::string& payload) {
    if(!L)throw std::runtime_error("Engine not initialized");
    lua_getglobal(L,"AndroidRequest");lua_pushlstring(L,op.data(),op.size());lua_pushlstring(L,payload.data(),payload.size());
    if(lua_pcall(L,2,1,0))throw luaError(L);
    size_t len;const char* res=lua_tolstring(L,-1,&len);if(!res){lua_pop(L,1);throw std::runtime_error("Invalid response");}
    std::string ret(res,len);lua_pop(L,1);return ret;
}
