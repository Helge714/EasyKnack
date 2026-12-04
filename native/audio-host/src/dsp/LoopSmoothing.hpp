#pragma once
#include <algorithm>
#include <cmath>
#include <cstddef>

namespace easyknack {
inline double loopSmoothingWidth(double milliseconds,double rate,std::size_t length)noexcept{
    return std::isfinite(milliseconds)&&milliseconds>0
        ?std::min(static_cast<double>(length/2),std::max(1.,std::round(milliseconds*rate/1000.))):0;
}
// Match both endpoints at their midpoint without shortening the loop or fading to silence.
// Applied to integer frames before interpolation; width is the duration on each side.
inline float smoothLoopSample(float value,std::size_t index,std::size_t length,
                              double width,float first,float last)noexcept{
    if(width<=0||length<2)return value;
    double distance=0,correction=0;
    if(index<width){distance=index;correction=(double(last)-first)*.5;}
    else if(length-1-index<width){distance=length-1-index;correction=(double(first)-last)*.5;}
    else return value;
    return static_cast<float>(value+correction*(.5+.5*std::cos(3.14159265358979323846*distance/width)));
}
}
