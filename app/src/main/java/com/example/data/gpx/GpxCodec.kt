package com.example.data.gpx

import android.util.Xml
import com.example.data.model.GeoPoint
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.StringWriter
import java.util.Locale

data class ParsedGpxRoute(
    val name: String,
    val points: List<GeoPoint>
)

object GpxCodec {

    fun parse(inputStream: InputStream): ParsedGpxRoute {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(inputStream, null)

        var routeName = "Imported GPX Track"
        val trackPoints = mutableListOf<GeoPoint>()
        val routePoints = mutableListOf<GeoPoint>()
        val wayPoints = mutableListOf<GeoPoint>()

        var currentTag: String? = null
        var currentLat: Double? = null
        var currentLon: Double? = null
        var currentEle: Double = 28.0
        var insideTrackOrRoute = false

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    val name = parser.name?.lowercase(Locale.US)
                    currentTag = name
                    when (name) {
                        "trk", "rte" -> insideTrackOrRoute = true
                        "trkpt", "rtept", "wpt" -> {
                            currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull()
                            currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull()
                            currentEle = 28.0
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "ele" -> currentEle = text.toDoubleOrNull() ?: currentEle
                            "name" -> if (insideTrackOrRoute || routeName == "Imported GPX Track") {
                                routeName = text
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.name?.lowercase(Locale.US)) {
                        "trkpt" -> {
                            val lat = currentLat
                            val lon = currentLon
                            if (lat != null && lon != null) {
                                trackPoints.add(GeoPoint(lat, lon, currentEle))
                            }
                            currentLat = null
                            currentLon = null
                        }
                        "rtept" -> {
                            val lat = currentLat
                            val lon = currentLon
                            if (lat != null && lon != null) {
                                routePoints.add(GeoPoint(lat, lon, currentEle))
                            }
                            currentLat = null
                            currentLon = null
                        }
                        "wpt" -> {
                            val lat = currentLat
                            val lon = currentLon
                            if (lat != null && lon != null) {
                                wayPoints.add(GeoPoint(lat, lon, currentEle))
                            }
                            currentLat = null
                            currentLon = null
                        }
                        "trk", "rte" -> insideTrackOrRoute = false
                    }
                    currentTag = null
                }
            }
            eventType = parser.next()
        }

        val resolved = when {
            trackPoints.isNotEmpty() -> trackPoints
            routePoints.isNotEmpty() -> routePoints
            else -> wayPoints
        }
        return ParsedGpxRoute(name = routeName, points = resolved)
    }

    fun exportToGpx(routeName: String, points: List<GeoPoint>): String {
        val serializer = Xml.newSerializer()
        val writer = StringWriter()
        serializer.setOutput(writer)
        serializer.startDocument("UTF-8", true)
        serializer.startTag(null, "gpx")
        serializer.attribute(null, "version", "1.1")
        serializer.attribute(null, "creator", "GeoShift 3D")
        serializer.attribute(null, "xmlns", "http://www.topografix.com/GPX/1/1")

        serializer.startTag(null, "trk")
        serializer.startTag(null, "name")
        serializer.text(routeName)
        serializer.endTag(null, "name")
        serializer.startTag(null, "trkseg")
        points.forEach { pt ->
            serializer.startTag(null, "trkpt")
            serializer.attribute(null, "lat", String.format(Locale.US, "%.6f", pt.latitude))
            serializer.attribute(null, "lon", String.format(Locale.US, "%.6f", pt.longitude))
            serializer.startTag(null, "ele")
            serializer.text(String.format(Locale.US, "%.1f", pt.altitude))
            serializer.endTag(null, "ele")
            serializer.endTag(null, "trkpt")
        }
        serializer.endTag(null, "trkseg")
        serializer.endTag(null, "trk")
        serializer.endTag(null, "gpx")
        serializer.endDocument()
        return writer.toString()
    }
}
