-keep class com.solson.inference.nativeengine.NativeLlamaBridge { *; }
-keep class com.solson.inference.nativeengine.NativeLlamaBridge$* { *; }
-keepclassmembers class * implements com.solson.inference.nativeengine.NativeLlamaBridge$GenerationCallback {
    public void onPhase(int);
    public void onTokenCount(int);
}
-keepattributes Signature,*Annotation*
