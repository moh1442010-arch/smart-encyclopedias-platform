package com.mohammedmustafa.almizan.bakery;

import android.app.Activity;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Direct ESC/POS raster printing. Supports common Bluetooth SPP, USB bulk-out
 * printer interfaces and raw TCP (normally port 9100). Proprietary protocols
 * and non-ESC/POS devices continue to use Android Print Services.
 */
public final class ThermalPrinterService {
    public interface Callback { void onResult(boolean success,String message); }
    private static final String USB_PERMISSION="com.mohammedmustafa.almizan.bakery.USB_PRINTER_PERMISSION";
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private ThermalPrinterService(){}

    public static List<BluetoothDevice> pairedBluetooth(Context context) {
        if(Build.VERSION.SDK_INT>=31 && context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
            throw new SecurityException("يلزم السماح بالاتصال بأجهزة Bluetooth");
        BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
        if(adapter==null)throw new IllegalStateException("لا يدعم هذا الهاتف Bluetooth");
        Set<BluetoothDevice> bonded=adapter.getBondedDevices();
        return new ArrayList<>(bonded);
    }

    public static List<UsbDevice> usbDevices(Context context) {
        UsbManager manager=(UsbManager)context.getSystemService(Context.USB_SERVICE);
        List<UsbDevice> result=new ArrayList<>();
        if(manager==null)return result;
        for(UsbDevice device:manager.getDeviceList().values())if(findPrinterEndpoint(device)!=null)result.add(device);
        return result;
    }

    public static void printBluetooth(Context context,String address,String text,int paperWidth,Callback callback) {
        final byte[] data=encode(text,paperWidth);
        new Thread(()->{
            BluetoothSocket socket=null;
            try {
                if(Build.VERSION.SDK_INT>=31 && context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)
                    throw new SecurityException("يلزم السماح بالاتصال بأجهزة Bluetooth");
                BluetoothAdapter adapter=BluetoothAdapter.getDefaultAdapter();
                if(adapter==null)throw new IllegalStateException("Bluetooth غير متاح");
                BluetoothDevice device=adapter.getRemoteDevice(address);
                socket=device.createRfcommSocketToServiceRecord(SPP);socket.connect();
                OutputStream out=socket.getOutputStream();out.write(data);out.flush();
                callback.onResult(true,"تم إرسال أمر الطباعة إلى الطابعة.");
            } catch(Exception e){callback.onResult(false,"فشلت الطباعة عبر Bluetooth: "+e.getMessage());}
            finally{if(socket!=null)try{socket.close();}catch(Exception ignored){}}
        },"AlMizan-BT-Print").start();
    }

    public static void printTcp(String host,int port,String text,int paperWidth,Callback callback) {
        final byte[] data=encode(text,paperWidth);
        new Thread(()->{
            try(Socket socket=new Socket()){
                socket.connect(new InetSocketAddress(host,port),7000);socket.setSoTimeout(7000);
                OutputStream out=socket.getOutputStream();out.write(data);out.flush();
                callback.onResult(true,"تم إرسال أمر الطباعة إلى عنوان الشبكة.");
            }catch(Exception e){callback.onResult(false,"فشلت الطباعة عبر الشبكة: "+e.getMessage());}
        },"AlMizan-TCP-Print").start();
    }

    public static void printUsb(Activity activity,UsbDevice device,String text,int paperWidth,Callback callback) {
        UsbManager manager=(UsbManager)activity.getSystemService(Context.USB_SERVICE);
        if(manager==null){callback.onResult(false,"خدمة USB غير متاحة");return;}
        if(manager.hasPermission(device)){sendUsb(manager,device,encode(text,paperWidth),callback);return;}
        final BroadcastReceiver[] holder=new BroadcastReceiver[1];
        holder[0]=new BroadcastReceiver(){
            @Override public void onReceive(Context context,Intent intent){
                if(!USB_PERMISSION.equals(intent.getAction()))return;
                try{activity.unregisterReceiver(this);}catch(Exception ignored){}
                boolean granted=intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false);
                if(granted)sendUsb(manager,device,encode(text,paperWidth),callback);
                else callback.onResult(false,"لم تمنح إذن USB للطابعة.");
            }
        };
        IntentFilter filter=new IntentFilter(USB_PERMISSION);
        if(Build.VERSION.SDK_INT>=33)activity.registerReceiver(holder[0],filter,Context.RECEIVER_NOT_EXPORTED);
        else activity.registerReceiver(holder[0],filter);
        int flags=PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
        PendingIntent permission=PendingIntent.getBroadcast(activity,device.getDeviceId(),new Intent(USB_PERMISSION).setPackage(activity.getPackageName()),flags);
        manager.requestPermission(device,permission);
    }

    private static void sendUsb(UsbManager manager,UsbDevice device,byte[] data,Callback callback) {
        new Thread(()->{
            UsbDeviceConnection connection=null;
            try{
                UsbEndpoint endpoint=findPrinterEndpoint(device);
                if(endpoint==null)throw new IllegalStateException("واجهة USB لا تعرض منفذ طباعة Bulk OUT");
                UsbInterface intf=findPrinterInterface(device,endpoint);
                connection=manager.openDevice(device);
                if(connection==null)throw new IllegalStateException("تعذر فتح جهاز USB");
                if(!connection.claimInterface(intf,true))throw new IllegalStateException("تعذر حجز واجهة الطابعة");
                int offset=0;
                while(offset<data.length){
                    int count=Math.min(4096,data.length-offset);
                    int sent=connection.bulkTransfer(endpoint,data,offset,count,10000);
                    if(sent<=0)throw new IllegalStateException("انقطع إرسال بيانات الطباعة عبر USB");
                    offset+=sent;
                }
                callback.onResult(true,"تم إرسال أمر الطباعة عبر USB.");
            }catch(Exception e){callback.onResult(false,"فشلت الطباعة عبر USB: "+e.getMessage());}
            finally{if(connection!=null)connection.close();}
        },"AlMizan-USB-Print").start();
    }

    private static UsbEndpoint findPrinterEndpoint(UsbDevice device) {
        for(int i=0;i<device.getInterfaceCount();i++){
            UsbInterface intf=device.getInterface(i);
            for(int j=0;j<intf.getEndpointCount();j++){
                UsbEndpoint ep=intf.getEndpoint(j);
                if(ep.getDirection()==UsbConstants.USB_DIR_OUT&&ep.getType()==UsbConstants.USB_ENDPOINT_XFER_BULK)return ep;
            }
        }
        return null;
    }
    private static UsbInterface findPrinterInterface(UsbDevice device,UsbEndpoint endpoint) {
        for(int i=0;i<device.getInterfaceCount();i++){
            UsbInterface intf=device.getInterface(i);
            for(int j=0;j<intf.getEndpointCount();j++)if(intf.getEndpoint(j).getAddress()==endpoint.getAddress())return intf;
        }
        return null;
    }


    private static java.lang.ref.WeakReference<Activity> permissionActivity;
    private static String permissionText;
    private static int permissionWidth;

    /** Shared print chooser for bakery, factory, invoices, reports and party ledgers. */
    public static void printWithOptions(Activity activity,String businessName,String jobName,String body) {
        new LocalizedAlertDialogBuilder(activity).setTitle("إرسال إلى الطابعة")
            .setItems(new String[]{"خدمة الطباعة في Android","طابعة حرارية ESC/POS مباشرة"},(d,which)->{
                if(which==0)PrinterService.print(activity,businessName,jobName,body);
                else choosePaperAndTransport(activity,businessName,jobName,body);
            }).setNegativeButton("إلغاء",null).show();
    }

    private static void choosePaperAndTransport(Activity activity,String businessName,String jobName,String body) {
        new LocalizedAlertDialogBuilder(activity).setTitle("عرض الورق")
            .setItems(new String[]{"58 مم","80 مم"},(d,widthIndex)->{
                int width=widthIndex==0?58:80;
                new LocalizedAlertDialogBuilder(activity).setTitle("الطباعة الحرارية ESC/POS")
                    .setItems(new String[]{"Bluetooth — طابعة مقترنة","USB — طابعة موصولة","Wi-Fi / LAN — عنوان IP"},(dialog,transport)->{
                        String receipt=(businessName==null?"":businessName+"\\n")+jobName+"\\n\\n"+(body==null?"":body);
                        if(transport==0)chooseBluetooth(activity,receipt,width);
                        else if(transport==1)chooseUsb(activity,receipt,width);
                        else chooseNetwork(activity,receipt,width);
                    }).setNegativeButton("إلغاء",null).show();
            }).setNegativeButton("إلغاء",null).show();
    }

    private static void chooseBluetooth(Activity activity,String receipt,int width) {
        if(Build.VERSION.SDK_INT>=31&&activity.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            permissionActivity=new java.lang.ref.WeakReference<>(activity);permissionText=receipt;permissionWidth=width;
            activity.requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},7202);return;
        }
        try {
            List<BluetoothDevice> devices=pairedBluetooth(activity);
            if(devices.isEmpty()){android.widget.Toast.makeText(activity,"لا توجد طابعات Bluetooth مقترنة.",android.widget.Toast.LENGTH_LONG).show();return;}
            String[] labels=new String[devices.size()];
            for(int i=0;i<devices.size();i++){BluetoothDevice device=devices.get(i);String name=device.getName();labels[i]=(name==null?"Bluetooth printer":name)+" — "+device.getAddress();}
            new LocalizedAlertDialogBuilder(activity).setTitle("اختر الطابعة المقترنة").setItems(labels,(d,index)->printBluetooth(activity,devices.get(index).getAddress(),receipt,width,
                (ok,message)->activity.runOnUiThread(()->android.widget.Toast.makeText(activity,message,android.widget.Toast.LENGTH_LONG).show())))
                .setNegativeButton("إلغاء",null).show();
        } catch(Exception e){android.widget.Toast.makeText(activity,e.getMessage(),android.widget.Toast.LENGTH_LONG).show();}
    }

    public static void onPermissionResult(Activity activity,int requestCode,int[] grantResults) {
        if(requestCode!=7202)return;
        String text=permissionText;int width=permissionWidth;
        Activity pending=permissionActivity==null?null:permissionActivity.get();
        permissionActivity=null;permissionText=null;
        if(pending!=activity||grantResults==null||grantResults.length==0||grantResults[0]!=PackageManager.PERMISSION_GRANTED){
            android.widget.Toast.makeText(activity,"لم يتم منح إذن Bluetooth للطباعة.",android.widget.Toast.LENGTH_LONG).show();return;
        }
        chooseBluetooth(activity,text,width);
    }

    private static void chooseUsb(Activity activity,String receipt,int width) {
        List<UsbDevice> devices=usbDevices(activity);
        if(devices.isEmpty()){android.widget.Toast.makeText(activity,"لم يتم العثور على طابعة USB متوافقة. تحقق من OTG والطاقة.",android.widget.Toast.LENGTH_LONG).show();return;}
        String[] labels=new String[devices.size()];
        for(int i=0;i<devices.size();i++){UsbDevice device=devices.get(i);labels[i]="USB "+device.getVendorId()+":"+device.getProductId();}
        new LocalizedAlertDialogBuilder(activity).setTitle("اختر طابعة USB").setItems(labels,(d,index)->printUsb(activity,devices.get(index),receipt,width,
            (ok,message)->activity.runOnUiThread(()->android.widget.Toast.makeText(activity,message,android.widget.Toast.LENGTH_LONG).show())))
            .setNegativeButton("إلغاء",null).show();
    }

    private static void chooseNetwork(Activity activity,String receipt,int width) {
        android.widget.LinearLayout form=new android.widget.LinearLayout(activity);form.setOrientation(android.widget.LinearLayout.VERTICAL);form.setPadding(20,8,20,4);
        android.widget.EditText host=new android.widget.EditText(activity);host.setSingleLine(true);host.setHint("عنوان IP للطابعة");
        android.widget.EditText port=new android.widget.EditText(activity);port.setSingleLine(true);port.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);port.setText("9100");port.setHint("المنفذ");
        form.addView(host);form.addView(port);
        new LocalizedAlertDialogBuilder(activity).setTitle("طابعة الشبكة").setView(form).setNegativeButton("إلغاء",null).setPositiveButton("طباعة",(d,w)->{
            try{String address=host.getText().toString().trim();int p=Integer.parseInt(port.getText().toString().trim());if(address.isEmpty()||p<1||p>65535)throw new IllegalArgumentException();
                printTcp(address,p,receipt,width,(ok,message)->activity.runOnUiThread(()->android.widget.Toast.makeText(activity,message,android.widget.Toast.LENGTH_LONG).show()));
            }catch(Exception e){android.widget.Toast.makeText(activity,"أدخل عنوان IP ومنفذًا صحيحًا.",android.widget.Toast.LENGTH_LONG).show();}
        }).show();
    }

    /** Arabic text is rasterized by Android so printers do not depend on a particular Arabic code page. */
    public static byte[] encode(String text,int paperWidth) {
        int width=(paperWidth==58)?384:576;
        TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        paint.setColor(Color.BLACK);paint.setTextSize(paperWidth==58?22f:25f);
        paint.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.NORMAL));
        String value=(text==null?"":text);
        StaticLayout layout=StaticLayout.Builder.obtain(value,0,value.length(),paint,width-24)
            .setAlignment(Layout.Alignment.ALIGN_OPPOSITE)
            .setTextDirection(android.text.TextDirectionHeuristics.RTL)
            .setLineSpacing(5f,1f).build();
        int height=Math.max(64,layout.getHeight()+24);
        if(height>24000)throw new IllegalArgumentException("المستند أطول من الحد المدعوم للطباعة الحرارية");
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);canvas.drawColor(Color.WHITE);canvas.save();canvas.translate(12,12);layout.draw(canvas);canvas.restore();
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(0x1B);out.write(0x40); // ESC @ initialize
        out.write(0x1B);out.write(0x61);out.write(0x01); // center
        int bytesPerRow=(width+7)/8;
        out.write(0x1D);out.write(0x76);out.write(0x30);out.write(0x00);
        out.write(bytesPerRow&0xFF);out.write((bytesPerRow>>8)&0xFF);
        out.write(height&0xFF);out.write((height>>8)&0xFF);
        int[] row=new int[width];
        for(int y=0;y<height;y++){
            bitmap.getPixels(row,0,width,0,y,width,1);
            for(int bx=0;bx<bytesPerRow;bx++){
                int packed=0;
                for(int bit=0;bit<8;bit++){
                    int x=bx*8+bit;
                    if(x<width&&Color.red(row[x])<160)packed|=(0x80>>bit);
                }
                out.write(packed);
            }
        }
        bitmap.recycle();
        out.write(0x1B);out.write(0x64);out.write(0x03); // feed
        out.write(0x1D);out.write(0x56);out.write(0x01); // partial cut when cutter exists
        return out.toByteArray();
    }
}
