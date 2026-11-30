# Rules for the release build (R8). Most libraries ship their own consumer rules; only what the app needs is here.

# Keep line numbers so crash reports from testers can be read.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Every @Serializable class of the app is built or read through its serializer, which Retrofit and the navigation
# library look up by reflection from the class name (navigation routes, and the request and response bodies of the API).
# R8 removes a response class that no code reads: "Request access" (veterinarian/{id}/clients/{rancherId}) returns a
# link the app never inspects, so in release 0.3.2 Retrofit found no serializer for it and the call failed before it was
# sent, with "Something went wrong" (the debug build never shrinks and hid it).
-keep @kotlinx.serialization.Serializable class com.anitec.platform.** { *; }

# ML Kit (barcode scanner) discovers its components by reflection: the manifest lists the registrar classes and
# ComponentDiscovery calls their no-argument constructor. R8 removes that constructor because nothing calls it in code,
# MlKitContext then has no barcode component and BarcodeScanning.getClient() throws a NullPointerException, which
# closed the app on the "Escanear arete" screen as soon as the camera permission was granted (release 0.3.0).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
