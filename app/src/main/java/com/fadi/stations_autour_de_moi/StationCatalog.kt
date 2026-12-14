package com.fadi.stations_autour_de_moi

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File

internal data class Station(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val interchangeId: String?,
    val lines: List<StationLine>,
)

internal data class StationLine(
    val id: String,
    val mode: StationMode,
    val name: String,
    val operators: String,
    val backgroundRgb: Int?,
    val foregroundRgb: Int?,
)

internal enum class StationMode { METRO, RER, TRANSILIEN }

internal class StationCatalog(val stations: List<Station>) {
    val byId = stations.associateBy { it.id }
    private val byInterchange = stations
        .filter { it.interchangeId != null }
        .groupBy { it.interchangeId }

    fun connectionsFor(station: Station): List<Station> =
        byInterchange[station.interchangeId].orEmpty().filter { it.id != station.id }
}

internal fun loadStationCatalog(context: Context): StationCatalog {
    // SQLite needs a file path. Each load uses a fresh copy of the bundled database.
    val file = File.createTempFile("station-catalog-", ".sqlite3", context.cacheDir)
    try {
        context.assets.open("stations.sqlite3").use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        return SQLiteDatabase.openDatabase(
            file.path, null, SQLiteDatabase.OPEN_READONLY,
        ).use { database ->
            val linesByStation = mutableMapOf<String, MutableList<StationLine>>()
            database.rawQuery(
                """
                SELECT station_lines.station_id, lines.id, lines.mode, lines.name, lines.operators,
                    lines.background_rgb, lines.foreground_rgb
                FROM station_lines JOIN lines ON lines.id = station_lines.line_id
                ORDER BY lines.mode, CAST(lines.name AS INTEGER), lines.name
                """.trimIndent(),
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val line = StationLine(
                        id = cursor.getString(1),
                        mode = StationMode.valueOf(cursor.getString(2)),
                        name = cursor.getString(3),
                        operators = cursor.getString(4),
                        backgroundRgb = if (cursor.isNull(5)) null else cursor.getInt(5),
                        foregroundRgb = if (cursor.isNull(6)) null else cursor.getInt(6),
                    )
                    linesByStation.getOrPut(cursor.getString(0)) { mutableListOf() }.add(line)
                }
            }

            val stations = database.rawQuery(
                "SELECT id, name, latitude, longitude, interchange_id FROM stations ORDER BY name",
                null,
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val stationId = cursor.getString(0)
                        add(
                            Station(
                                id = stationId,
                                name = cursor.getString(1),
                                latitude = cursor.getDouble(2),
                                longitude = cursor.getDouble(3),
                                interchangeId = cursor.getString(4),
                                lines = linesByStation[stationId].orEmpty(),
                            ),
                        )
                    }
                }
            }
            StationCatalog(stations)
        }
    } finally {
        file.delete()
    }
}
