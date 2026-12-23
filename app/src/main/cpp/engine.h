#pragma once
#include <string>
struct lua_State;
class Engine {
    lua_State* L=nullptr;
public:
    Engine()=default;
    ~Engine();
    Engine(const Engine&)=delete;
    Engine& operator=(const Engine&)=delete;
    void init(const std::string& path);
    std::string request(const std::string& op,const std::string& payload);
};
