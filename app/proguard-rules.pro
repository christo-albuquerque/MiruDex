# Keep the release build honest about what it links.

# Room and kotlinx.serialization keep their metadata.
-keepattributes *Annotation*, InnerClasses
-dontwarn kotlinx.serialization.**
