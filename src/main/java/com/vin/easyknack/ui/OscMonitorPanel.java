package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.GLContainer;
import com.vingame.glswing.ui.*;
import java.util.*;

final class OscMonitorPanel extends GLContainer implements AutoCloseable {
    private final OscDrivers drivers;
    private final GLList<OscMonitor.Row> sources=new GLList<>();
    private final GLList<MidiDrivers.Address> targets=new GLList<>();
    private final GLScrollPane sourceScroll=new GLScrollPane(sources),targetScroll=new GLScrollPane(targets);
    private final GLNumberSpinner port=new GLNumberSpinner(1,65535,9000);
    private final GLCheckBox network=new GLCheckBox(AppText.text("osc.network"));
    private final GLTextEditor filter=new GLTextEditor();
    private final GLLabel status=new GLLabel(""),details=new GLLabel(""),sourceLabel=new GLLabel(AppText.text("osc.sources")),targetLabel=new GLLabel(AppText.text("osc.targets")),filterLabel=new GLLabel(AppText.text("osc.filter"));
    private final GLButton start=new GLButton(AppText.text("osc.start")),stop=new GLButton(AppText.text("osc.stop")),clear=new GLButton(AppText.text("osc.clear")),assign=new GLButton(AppText.text("osc.assign")),manual=new GLButton(AppText.text("osc.manual")),remove=new GLButton(AppText.text("osc.remove"));
    private List<OscMonitor.Row> shown=List.of();
    private List<MidiDrivers.Address> shownTargets=List.of();
    private long nextTargets;
    private String actionError="";
    private final javax.swing.Timer timer=new javax.swing.Timer(100,e->refresh());
    OscMonitorPanel(OscDrivers drivers,MidiDrivers.Address selected){
        this.drivers=drivers;port.setIntegerValuesOnly(true);
        for(var c:List.of(sourceScroll,targetScroll,port,network,filter,status,details,sourceLabel,targetLabel,filterLabel,start,stop,clear,assign,manual,remove))addGL(c);
        sources.setItemTextProvider(row->(System.nanoTime()-row.received<350_000_000L?"* ":"  ")+row.text());
        targets.setItemTextProvider(a->drivers.label(a)+(drivers.binding(a)==null?"":" ← "+drivers.binding(a).address()+" ["+(drivers.binding(a).argument()+1)+"]"));
        var entries=drivers.availableTargets();shownTargets=entries;targets.setItems(entries);if(selected!=null)targets.setSelectedIndex(entries.indexOf(selected));
        var current=selected==null?null:drivers.binding(selected);if(current!=null){port.setValue(current.endpoint().port());network.setSelected(current.endpoint().host().equals("0.0.0.0"));}
        start.addActionListener(e->drivers.monitor(new OscInput.Endpoint(network.isSelected()?"0.0.0.0":"127.0.0.1",(int)port.getValue())));
        stop.addActionListener(e->drivers.monitor(null));clear.addActionListener(e->drivers.monitor.clear());
        assign.addActionListener(e->configure(sources.getSelectedValue()));manual.addActionListener(e->configure(null));
        remove.addActionListener(e->{var target=targets.getSelectedValue();if(target!=null)try{drivers.assign(target,null);actionError="";}catch(RuntimeException ex){actionError=ex.getMessage();}});
        timer.start();refresh();
    }
    private void configure(OscMonitor.Row row){var a=targets.getSelectedValue();if(a!=null)try{drivers.configure(a,row,this);actionError="";}catch(RuntimeException ex){actionError=ex.getMessage();}}
    void refresh(){
        if(System.nanoTime()>=nextTargets){nextTargets=System.nanoTime()+1_000_000_000L;var entries=drivers.availableTargets();if(!entries.equals(shownTargets)){var chosen=targets.getSelectedValue();shownTargets=entries;targets.setItems(entries);if(chosen!=null&&entries.contains(chosen))targets.setSelectedIndex(entries.indexOf(chosen));}}
        var rows=drivers.monitor.rows(filter.getText());var selected=sources.getSelectedValue();
        if(!rows.equals(shown)){shown=rows;sources.setItems(rows);if(selected!=null&&rows.contains(selected))sources.setSelectedIndex(rows.indexOf(selected));}
        sources.invalidateRecording();sources.repaintGL();targets.invalidateRecording();targets.repaintGL();
        var target=targets.getSelectedValue();var row=sources.getSelectedValue();
        assign.setEnabled(target!=null&&row!=null&&row.numeric());manual.setEnabled(target!=null);remove.setEnabled(target!=null&&drivers.binding(target)!=null);
        status.setText(drivers.status());
        details.setText(!actionError.isEmpty()?actionError:row==null?AppText.text("osc.hint"):AppText.format("osc.details",row.displayValue(),row.numeric()?row.minimum:"—",row.numeric()?row.maximum:"—",row.count)+(target==null?"":" → "+drivers.currentValue(target)));
    }
    public void close(){timer.stop();drivers.monitor(null);}
    @Override protected void resized(float w,float h){
        port.setBounds(12,12,100,28);network.setBounds(124,12,260,28);start.setBounds(396,12,140,28);stop.setBounds(548,12,140,28);clear.setBounds(700,12,160,28);
        status.setBounds(12,48,w-24,28);filterLabel.setBounds(12,84,180,28);filter.setBounds(196,84,w-208,28);
        float half=(w-36)*.5f;sourceLabel.setBounds(12,120,half,28);targetLabel.setBounds(24+half,120,half,28);
        sourceScroll.setBounds(12,152,half,Math.max(0,h-260));targetScroll.setBounds(24+half,152,half,Math.max(0,h-260));
        details.setBounds(12,h-96,w-24,28);assign.setBounds(12,h-52,200,32);manual.setBounds(224,h-52,260,32);remove.setBounds(496,h-52,240,32);
    }
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
}
