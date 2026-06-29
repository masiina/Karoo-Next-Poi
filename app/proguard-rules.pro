# Keep karoo-ext models (serialized via kotlinx.serialization)
-keep class io.hammerhead.karooext.models.** { *; }
-keep class io.hammerhead.karooext.internal.** { *; }

# Keep extension service and activity (referenced by name in AndroidManifest)
-keep class karoo.next.poi.on.route.PoiExtension { *; }
-keep class karoo.next.poi.on.route.MainActivity { *; }

# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep Mapbox Turf (used for geo calculations)
-keep class com.mapbox.** { *; }

# Keep Glance/Compose (used for RemoteViews rendering)
-keep class androidx.glance.** { *; }
