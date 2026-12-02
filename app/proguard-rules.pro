# QRLens (com.qrlens.dip) R8 / ProGuard optimization & keep rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Strip verbose debug/verbose logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Keep ML Kit & CameraX reflective internals safe under R8
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
