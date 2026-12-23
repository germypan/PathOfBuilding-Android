#include "engine.h"
#include <iostream>
#include <string>
int main(int argc,char** argv){
    if(argc!=2)return 2;
    try {
        Engine e;e.init(argv[1]);
        std::string line;
        while(std::getline(std::cin,line)){
            auto tab=line.find('\t');
            std::cout<<"RESULT "<<e.request(line.substr(0,tab),tab==std::string::npos?"{}":line.substr(tab+1))<<std::endl;
        }
    } catch(const std::exception& e){std::cerr<<e.what()<<std::endl;return 1;}
}
