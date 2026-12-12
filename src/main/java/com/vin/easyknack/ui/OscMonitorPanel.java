package com.vin.easyknack.ui;

import com.vin.easyknack.audio.OscInput;
import com.vingame.glswing.component.*;
import com.vingame.glswing.ui.*;
import java.util.*;

/** Input-only diagnostics. Assignments are edited at their target, never in the monitor. */
final class OscMonitorPanel extends GLContainer implements AutoCloseable {
    private final GLList<OscMonitor.Row> sources=new GLList<>();
    private final GLScrollPane scroll=new GLScrollPane(sources);
    private final GLNumberSpinner port=new GLNumberSpinner(1,65535,9000);
    private final GLCheckBox network=new GLCheckBox(AppText.text("driver.network"));
    private final GLTextEditor filter=new GLTextEditor();
    private final GLLabel status=new GLLabel(""),details=new GLLabel(""),portLabel=new GLLabel(AppText.text("osc.port")),filterLabel=new GLLabel(AppText.text("osc.filter"));
    private final GLButton start=new GLButton(AppText.text("osc.start")),stop=new GLButton(AppText.text("osc.stop")),clear=new GLButton(AppText.text("osc.clear"));
    private List<OscMonitor.Row> shown=List.of();
    private OscInput.Subscription subscription;private OscInput.Endpoint endpoint;
    private final javax.swing.Timer timer=new javax.swing.Timer(100,e->refresh());
    OscMonitorPanel(){
        port.setIntegerValuesOnly(true);for(var c:List.of(scroll,port,network,filter,status,details,portLabel,filterLabel,start,stop,clear))addGL(c);
        sources.setItemTextProvider(row->row.text()+" · "+AppText.format("osc.eventCount",row.count));
        start.addActionListener(e->{
            if(subscription!=null&&!subscription.error().isEmpty()){subscription.retry();refresh();}
            else listen();
        });
        network.addActionListener(e->{if(subscription!=null)listen();});
        port.addChangeListener(e->{if(subscription!=null)listen();});
        stop.addActionListener(e->{stop();refresh();});clear.addActionListener(e->{OscMonitor.shared().clear(displayEndpoint());refresh();});
        timer.start();refresh();
    }
    OscMonitorPanel(OscDrivers ignored,MidiDrivers.Address selected){this();}
    private void listen(){
        stop();
        endpoint=displayEndpoint();
        subscription=OscInput.subscribe(endpoint,OscMonitor.shared()::accept);
        subscription.retry();
        refresh();
    }
    private void stop(){if(subscription!=null)subscription.close();subscription=null;}
    private OscInput.Endpoint displayEndpoint(){return subscription!=null?endpoint:new OscInput.Endpoint(network.isSelected()?"0.0.0.0":"127.0.0.1",(int)port.getValue());}
    void refresh(){
        var rows=OscMonitor.shared().rows(filter.getText()).stream().filter(r->r.key.endpoint().equals(displayEndpoint())).toList();var selected=sources.getSelectedValue();
        if(!rows.equals(shown)){shown=rows;sources.setItems(rows);if(selected!=null&&rows.contains(selected))sources.setSelectedIndex(rows.indexOf(selected));}
        sources.invalidateRecording();sources.repaintGL();
        start.setText(AppText.text(subscription!=null&&!subscription.error().isEmpty()?"osc.retry":"osc.start"));
        status.setText(subscription==null?AppText.text("osc.stopped"):subscription.error().isEmpty()?AppText.format("osc.listening",endpoint.host(),endpoint.port(),subscription.dropped()):AppText.format("osc.error",subscription.error())+ownerHint(subscription));
        var row=sources.getSelectedValue();details.setText(row==null?AppText.text("driver.osc.retention"):AppText.format("osc.details",row.displayValue(),row.numeric()?row.minimum:"—",row.numeric()?row.maximum:"—",row.count));
    }
    static String ownerHint(OscInput.Subscription subscription){
        var owners=subscription.portOwners();
        return owners.isEmpty()?"":" · "+AppText.format("osc.portOwners",String.join(", ",owners));
    }
    public void close(){timer.stop();stop();}
    @Override protected void resized(float w,float h){
        portLabel.setBounds(12,10,140,26);port.setBounds(156,10,90,28);network.setBounds(260,10,w-272,28);
        start.setBounds(12,50,160,28);stop.setBounds(184,50,160,28);clear.setBounds(356,50,Math.max(100,w-368),28);
        status.setBounds(12,90,w-24,28);filterLabel.setBounds(12,130,170,28);filter.setBounds(194,130,Math.max(0,w-206),28);
        scroll.setBounds(12,174,w-24,Math.max(0,h-232));details.setBounds(12,h-46,w-24,32);
    }
    @Override protected void record(com.vingame.glswing.rendering.GLContext2D c){}
}
