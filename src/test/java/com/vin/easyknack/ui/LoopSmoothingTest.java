package com.vin.easyknack.ui;

import static org.junit.jupiter.api.Assertions.*;
import com.vin.easyknack.nodes.*;
import com.vingame.glswing.node.model.GLNodeValue;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

class LoopSmoothingTest {
    @TempDir Path temp;
    @Test void correctionIsOptInAndHasNoSignalSocket(){
        for(var node:List.of(new AudioFileNode(),new FileBufferNode())){
            var state=new NodeState(node.defaults());
            assertEquals(0,state.number("loop-smoothing",-1),0);
            var row=node.layout(state).rows().stream().filter(r->r.id().equals("loop-smoothing")).findFirst().orElseThrow();
            assertTrue(row.isInspectorOnly());assertEquals(NodeBuilder.RowKind.EDITOR,row.kind());
        }
    }
    @Test @EnabledIfSystemProperty(named="easyknack.test.audio",matches="true")
    void endpointsMatchWithoutChangingTimingOrInteriorAndBothPlayersAgree()throws Exception{
        var pcm=temp.resolve("loop.ekpcm");int count=1024;
        var data=ByteBuffer.allocate(24+count*2*4).order(ByteOrder.LITTLE_ENDIAN);
        data.put("EKPCM001".getBytes()).putInt(48000).putInt(2).putLong(count);
        for(int i=0;i<count;i++){data.putFloat(.2f+.6f*i/(count-1));data.putFloat(-.4f+.2f*i/(count-1));}
        Files.write(pcm,data.array());
        var node=new AudioFileNode();var values=new HashMap<>(node.defaults());
        values.put("file",GLNodeValue.of("test.wav\n"+pcm));values.put("play",GLNodeValue.of(1.));
        values.put("loop",GLNodeValue.of(true));values.put("loop-smoothing",GLNodeValue.of(2.));
        String config="!"+NativeContractGenerator.fingerprint(node)+" "+node.encode(new NodeState(values),p->-1);
        var source=temp.resolve("loop.cpp");Files.writeString(source,"""
            #include "nodes/AudioFileNode.hpp"
            #include "nodes/FileBufferNode.hpp"
            #include "nodes/HistoryReaderNode.hpp"
            #include "nodes/PositionReaderNode.hpp"
            #include <cassert>
            using namespace easyknack;
            int main(){
              AudioFileNode player;std::istringstream config("%s");player.configure(config);
              auto file=FileBufferData::load(player.path);auto corrected=FileBufferData::load(player.path,0,0,2);assert(file!=corrected);
              for(int channel=0;channel<2;channel++){
                auto& h=file->channels[channel];auto n=h.samples.size();assert(n==1024);
                auto raw=[&](double p){return readBufferPosition(h,p,0).audio;};
                auto& smoothed=corrected->channels[channel];
                auto smooth=[&](double p){return readBufferPosition(smoothed,p,0).audio;};
                assert(std::abs(smooth(0)-smooth(n-1))<1e-7);
                assert(std::abs(smooth(0)-(raw(0)+raw(n-1))*.5f)<1e-7);
                assert(smooth(300)==raw(300));assert(smooth(700)==raw(700));
                assert(std::abs(smooth(n-.5)-smooth(0))<1e-7);
                float audio[256]{},silence[256]{};const float* inputs[4]{};
                ProcessContext c{inputs,4,audio,256,48000,silence,256};c.channelIndex=channel;
                player.position=n-128;player.wasPlaying=true;player.process(c);assert(player.underruns==0);
                for(int i=0;i<256;i++)assert(std::abs(audio[i]-smooth(n-128+i))<1e-7);
                assert(player.position==128);
                const DspResource* resources[]{&smoothed};c.resourceInputs=resources;
                HistoryReaderNode reader;reader.initialized=true;reader.historyIdentity=smoothed.identity;reader.cursor=n-128;
                reader.process(c);for(int i=0;i<256;i++)assert(std::abs(audio[i]-smooth(n-128+i))<1e-7);
                reader.speed=-.5;reader.cursor=10;reader.process(c);
                for(int i=0;i<256;i++)assert(std::abs(audio[i]-smooth(10-i*.5))<1e-7);
                PositionReaderNode position;position.position=.999f;position.process(c);
                assert(std::abs(audio[0]-smooth(double(position.position)*n))<1e-7);
                position.wrapping=false;position.position=0;position.process(c);assert(audio[0]==smooth(0));

              }
              assert(loopSmoothingWidth(20,48000,2)==1);
              assert(smoothLoopSample(.3f,0,1,1,.3f,.3f)==.3f);
            }
            """.formatted(config));
        RateConverterTest.compileAndRun(source,temp.resolve("loop.exe"),temp);
    }
}
