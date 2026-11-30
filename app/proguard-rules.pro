# Rules for the release build (R8). Most libraries ship their own consumer rules; only what the app needs is here.

# Keep line numbers so crash reports from testers can be read.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Navigation routes are @Serializable classes that the navigation library rebuilds from their names.
-keep @kotlinx.serialization.Serializable class com.anitec.platform.app.** { *; }

# ML Kit (barcode scanner) discovers its components by reflection: the manifest lists the registrar classes and
# ComponentDiscovery calls their no-argument constructor. R8 removes that constructor because nothing calls it in code,
# MlKitContext then has no barcode component and BarcodeScanning.getClient() throws a NullPointerException, which
# closed the app on the "Escanear arete" screen as soon as the camera permission was granted (release 0.3.0).
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
