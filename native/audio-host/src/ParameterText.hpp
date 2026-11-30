#pragma once
#include <iomanip>
#include <limits>
#include <locale>
#include <sstream>
namespace easyknack {
// Configuration-thread serialization; preserve sub-micro values and double precision.
inline std::string parameterNumber(double value){
    std::ostringstream text;text.imbue(std::locale::classic());
    text<<std::setprecision(std::numeric_limits<double>::max_digits10)<<value;return text.str();
}
}
