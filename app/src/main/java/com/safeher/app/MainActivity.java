package com.safeher.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PURPLE = 0xff7654b5, INK = 0xff29243a, MUTED = 0xff625d70;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ArrayList<Contact> contacts = new ArrayList<>();
    private LinearLayout body;
    private TextView status;
    private LocationManager locations;
    private LocationListener listener;
    private Runnable timeout;
    private LocationAction pendingPermission;
    private boolean locating;
    private interface LocationAction { void done(Location loc); }
    private static class Contact {
        final String name, phone;
        Contact(String name, String phone) { this.name = name; this.phone = phone; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        locations = (LocationManager) getSystemService(LOCATION_SERVICE);
        loadContacts();
        showHome();
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(text); v.setTextSize(size); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }
    private void add(View v, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        p.bottomMargin = dp(10); body.addView(v, p);
    }
    private void button(String text, int color, int textColor, int height, Runnable action) {
        Button b = new Button(this); b.setText(text); b.setAllCaps(false); b.setTextSize(17);
        b.setTextColor(textColor); b.setTypeface(Typeface.DEFAULT, Typeface.BOLD); b.setBackground(bg(color, 18));
        b.setPadding(dp(12), dp(8), dp(12), dp(8)); b.setOnClickListener(v -> action.run()); add(b, height);
    }
    private void showHome() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(0xfff8f5fc);
        body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(22),dp(24),dp(22),dp(22));
        scroll.addView(body); setContentView(scroll);
        add(label("SafeHer", 34, PURPLE, true), -2);
        add(label("Your personal safety companion", 16, MUTED, false), -2);
        button("SOS\nPrepare emergency SMS", 0xffba2444, Color.WHITE, 126, this::sos);
        status = label("Ready • " + contacts.size() + " saved contact(s)", 14, MUTED, false); add(status,-2);
        button("Emergency contacts", Color.WHITE, INK, 62, this::manageContacts);
        button("Share current location", Color.WHITE, INK, 62, () -> getLocation(loc -> {
            if (loc == null) { setStatus("Location unavailable. Enable location and try again."); return; }
            setStatus("Location found. Choose who to share it with.");
            Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, "My current location: " + mapLink(loc));
            launch(Intent.createChooser(share,"Share location"));
        }));
        button("Share live location", Color.WHITE, INK, 62, this::liveLocation);
        button("Nearby police stations", Color.WHITE, INK, 62, () -> getLocation(loc -> {
            String query = "police stations near me";
            if (loc != null) query = "police stations near " + loc.getLatitude() + "," + loc.getLongitude();
            setStatus("Opening Google Maps search.");
            launch(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))));
        }));
        button("Emergency dialer • 112", PURPLE, Color.WHITE, 58, () -> launch(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))));
        add(label("SMS and calls need your confirmation. Live sharing is managed in Google Maps. This is a student prototype, not a monitored emergency service.", 13, MUTED, false), -2);
    }
    private void setStatus(String text) { if (status != null) status.setText(text); }
    private void launch(Intent intent) {
        try { startActivity(intent); }
        catch (Exception e) { setStatus("No compatible app available."); Toast.makeText(this,"No compatible app available",Toast.LENGTH_LONG).show(); }
    }
    private void liveLocation() {
        new AlertDialog.Builder(this).setTitle("Share live location")
                .setMessage("In Google Maps, tap your profile picture → Location sharing → New share. Choose a duration and trusted contact. Stop sharing in Maps when finished. Google Maps and an internet connection are required.")
                .setPositiveButton("Open Maps", (d,w) -> {
                    Intent maps = getPackageManager().getLaunchIntentForPackage("com.google.android.apps.maps");
                    if (maps != null) launch(maps);
                    else launch(new Intent(Intent.ACTION_VIEW, Uri.parse("https://support.google.com/maps/answer/15437054")));
                }).setNegativeButton("Cancel", null).show();
    }
    private void loadContacts() {
        contacts.clear();
        try {
            JSONArray a = new JSONArray(getPreferences(MODE_PRIVATE).getString("contacts", "[]"));
            for (int i=0; i<a.length(); i++) {
                JSONObject c = a.getJSONObject(i); contacts.add(new Contact(c.getString("name"), c.getString("phone")));
            }
        } catch (Exception e) { Toast.makeText(this,"Could not load saved contacts",Toast.LENGTH_LONG).show(); }
    }
    private boolean saveContacts() {
        try {
            JSONArray a = new JSONArray();
            for (Contact c : contacts) { JSONObject o = new JSONObject(); o.put("name", c.name); o.put("phone", c.phone); a.put(o); }
            SharedPreferences p = getPreferences(MODE_PRIVATE);
            if (!p.edit().putString("contacts", a.toString()).commit()) throw new IllegalStateException();
            setStatus("Ready • " + contacts.size() + " saved contact(s)"); return true;
        } catch (Exception e) { Toast.makeText(this,"Could not save contacts",Toast.LENGTH_LONG).show(); return false; }
    }
    private void manageContacts() {
        String[] items = new String[contacts.size()];
        for (int i=0; i<items.length; i++) items[i] = contacts.get(i).name + "  •  " + contacts.get(i).phone;
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle("Emergency contacts")
                .setPositiveButton("Add contact", (v,w) -> editContact(-1)).setNegativeButton("Close", null);
        if (items.length == 0) d.setMessage("No contacts yet. Add a trusted person.");
        else d.setItems(items, (v,i) -> new AlertDialog.Builder(this).setTitle(contacts.get(i).name)
                .setItems(new String[]{"Edit contact", "Remove contact"}, (a,j) -> {
                    if (j==0) editContact(i); else new AlertDialog.Builder(this).setMessage("Remove this contact?")
                            .setPositiveButton("Remove",(x,y) -> { Contact old=contacts.remove(i); if(!saveContacts()) contacts.add(i,old); manageContacts(); })
                            .setNegativeButton("Cancel",null).show();
                }).show());
        d.show();
    }
    private void editContact(int index) {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(22),dp(8),dp(22),0);
        EditText name = new EditText(this); name.setHint("Name"); name.setSingleLine(true); form.addView(name);
        EditText phone = new EditText(this); phone.setHint("Phone number (include country code if needed)"); phone.setInputType(InputType.TYPE_CLASS_PHONE); form.addView(phone);
        if(index>=0) { name.setText(contacts.get(index).name); phone.setText(contacts.get(index).phone); }
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(index<0?"Add contact":"Edit contact").setView(form).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n=name.getText().toString().trim(), p=phone.getText().toString().replaceAll("[\\s()-]", "");
            if(n.isEmpty()) { name.setError("Enter a name"); return; }
            if(!p.matches("\\+?[0-9]{7,15}")) { phone.setError("Enter a valid phone number"); return; }
            Contact c = new Contact(n,p), old = index>=0?contacts.set(index,c):null;
            if(index<0) contacts.add(c);
            if(!saveContacts()) { if(index<0) contacts.remove(contacts.size()-1); else contacts.set(index,old); return; }
            dialog.dismiss(); manageContacts();
        })); dialog.show();
    }
    private void sos() {
        if (contacts.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("No emergency contacts")
                    .setMessage("Add a contact to prepare an SOS message, or open the emergency dialer now.")
                    .setPositiveButton("Add contact",(d,w)->editContact(-1))
                    .setNeutralButton("Dial 112",(d,w)->launch(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:112"))))
                    .setNegativeButton("Cancel",null).show(); return;
        }
        String[] names = new String[contacts.size()];
        for(int i=0;i<names.length;i++) names[i]=contacts.get(i).name + " • " + contacts.get(i).phone;
        new AlertDialog.Builder(this).setTitle("Choose SOS recipient").setItems(names,(d,i)-> {
            Contact c=contacts.get(i);
            getLocation(loc -> {
                String msg="SOS! I need help. Please contact me immediately.";
                msg += loc==null?" My location is currently unavailable.":" My current location: "+mapLink(loc);
                Intent sms=new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:"+c.phone)); sms.putExtra("sms_body",msg);
                setStatus("Review and send the SMS in your messaging app. SafeHer has not sent it."); launch(sms);
            });
        }).setNegativeButton("Cancel",null).show();
    }
    private String mapLink(Location l) {
        return String.format(Locale.US,"https://maps.google.com/?q=%.6f,%.6f",l.getLatitude(),l.getLongitude());
    }
    private boolean hasLocation() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED ||
                checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }
    private void getLocation(LocationAction action) {
        if(locating || pendingPermission!=null) { setStatus("A location request is already in progress."); return; }
        if(!hasLocation()) {
            pendingPermission=action;
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1); return;
        }
        locate(action);
    }
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(req,permissions,results);
        if(req==1 && pendingPermission!=null) {
            LocationAction action=pendingPermission; pendingPermission=null;
            if(hasLocation()) locate(action); else action.done(null);
        }
    }
    private void locate(LocationAction action) {
        if(locations==null) { action.done(null); return; }
        ArrayList<String> providers=new ArrayList<>(); Location recent=null;
        for(String p:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}) {
            try {
                if(!locations.isProviderEnabled(p)) continue;
                Location l=locations.getLastKnownLocation(p);
                if(l!=null && SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos()<=60_000_000_000L && (recent==null || l.getElapsedRealtimeNanos()>recent.getElapsedRealtimeNanos())) recent=l;
                providers.add(p);
            } catch(Exception ignored) { }
        }
        if(recent!=null) { action.done(recent); return; }
        if(providers.isEmpty()) { action.done(null); return; }
        locating=true; setStatus("Getting location (up to 8 seconds)…");
        listener=new LocationListener() {
            @Override public void onLocationChanged(Location l) { finishLocation(action,l); }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
            @Override public void onStatusChanged(String p,int s,Bundle b) { }
        };
        timeout=()->finishLocation(action,null); handler.postDelayed(timeout,8000);
        int count=0;
        for(String p:providers) try { locations.requestLocationUpdates(p,0L,0f,listener,Looper.getMainLooper()); count++; } catch(Exception ignored) { }
        if(count==0) finishLocation(action,null);
    }
    private void finishLocation(LocationAction action,Location loc) {
        if(!locating) return; stopLocation(); action.done(loc);
    }
    private void stopLocation() {
        locating=false;
        if(timeout!=null) handler.removeCallbacks(timeout); timeout=null;
        if(listener!=null && locations!=null) try { locations.removeUpdates(listener); } catch(Exception ignored) { }
        listener=null;
    }
    @Override protected void onDestroy() { stopLocation(); pendingPermission=null; super.onDestroy(); }
}
