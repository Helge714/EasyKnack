#pragma once
#include <iomanip>
#include <limits>
#include <locale>
#include <sstream>
#include <vector>
#include <stdexcept>
#include <initializer_list>
namespace easyknack {
// Configuration-thread serialization; preserve sub-micro values and double precision.
inline std::string parameterNumber(double value){
    std::ostringstream text;text.imbue(std::locale::classic());
    text<<std::setprecision(std::numeric_limits<double>::max_digits10)<<value;return text.str();
}
inline std::string replaceProgramToken(std::string encoded,std::initializer_list<std::size_t> path,const std::string& value){
    auto replace=[&](auto&& self,const std::string& hex,auto at,auto end)->std::string{
        if(at==end||hex.size()%2)throw std::invalid_argument("Invalid compiled parameter address");
        auto digit=[](char c)->unsigned{if(c>='0'&&c<='9')return c-'0';if(c>='a'&&c<='f')return c-'a'+10;if(c>='A'&&c<='F')return c-'A'+10;throw std::invalid_argument("Invalid compiled program encoding");};
        std::string decoded;decoded.reserve(hex.size()/2);for(std::size_t i=0;i<hex.size();i+=2)decoded+=char(digit(hex[i])*16+digit(hex[i+1]));
        std::istringstream input(decoded);input.imbue(std::locale::classic());std::vector<std::string> tokens;for(std::string token;input>>token;)tokens.push_back(token);
        if(*at>=tokens.size())throw std::invalid_argument("Compiled parameter address out of bounds");
        auto next=at;++next;tokens[*at]=next==end?value:self(self,tokens[*at],next,end);
        decoded.clear();for(const auto& token:tokens){if(!decoded.empty())decoded+=' ';decoded+=token;}
        static constexpr char digits[]="0123456789abcdef";std::string result;result.reserve(decoded.size()*2);for(unsigned char c:decoded){result+=digits[c>>4];result+=digits[c&15];}return result;
    };
    return replace(replace,encoded,path.begin(),path.end());
}
}
