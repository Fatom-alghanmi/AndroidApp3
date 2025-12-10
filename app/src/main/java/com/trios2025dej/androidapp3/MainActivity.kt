package com.trios2025dej.androidapp3

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationText: TextView
    private lateinit var addressText: TextView
    private lateinit var weatherText: TextView
    private lateinit var weatherIcon: ImageView

    private val LOCATION_PERMISSION_REQUEST = 100
    private lateinit var locationCallback: LocationCallback
    private val WEATHER_API_KEY = "286c6da131b8f5a2b5ff9ae1be91af7a" // <-- Replace with your OpenWeatherMap API Key

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        locationText = findViewById(R.id.latlngText)
        addressText = findViewById(R.id.addressText)
        weatherText = findViewById(R.id.weatherText)
        weatherIcon = findViewById(R.id.weatherIcon)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val location = result.lastLocation ?: return
                updateLocationUI(location)
                fetchWeather(location.latitude, location.longitude)
            }
        }

        checkLocationPermission()
    }

    // --- MENU ---
    override fun onCreateOptionsMenu(menu: android.view.Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_compass -> {
                startActivity(Intent(this, CompassActivity::class.java))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // --- LOCATION ---
    private fun checkLocationPermission() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_PERMISSION_REQUEST
            )
        } else startLocationUpdates()
    }

    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L)
            .setMinUpdateDistanceMeters(0f)
            .build()

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, mainLooper)
    }

    private fun updateLocationUI(location: Location) {
        val lat = String.format("%.6f", location.latitude)
        val lon = String.format("%.6f", location.longitude)
        locationText.text = "Lat / Lon: $lat / $lon"

        try {
            val geocoder = Geocoder(this, Locale.getDefault())
            val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
            addressText.text = if (!addresses.isNullOrEmpty()) {
                "Address:\n${addresses[0].getAddressLine(0)}"
            } else {
                "Address: Not found"
            }
        } catch (e: Exception) {
            addressText.text = "Address: Lookup failed"
        }
    }

    // --- WEATHER ---
    private fun fetchWeather(lat: Double, lon: Double) {
        val url =
            "https://api.openweathermap.org/data/2.5/weather?lat=$lat&lon=$lon&appid=$WEATHER_API_KEY&units=metric"

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val client = OkHttpClient()
                val request = Request.Builder().url(url).build()
                val response = client.newCall(request).execute()

                // Log HTTP code and body for debugging
                val code = response.code
                val bodyString = response.body?.string()
                println("HTTP Code: $code")
                println("Response: $bodyString")

                if (code != 200) {
                    // Show error on UI
                    withContext(Dispatchers.Main) {
                        weatherText.text = "Weather fetch error: HTTP $code"
                        weatherIcon.setImageResource(R.drawable.sun)
                    }
                    return@launch
                }

                // Parse JSON
                val json = JSONObject(bodyString!!)
                val temp = json.getJSONObject("main").getDouble("temp")
                val desc = json.getJSONArray("weather").getJSONObject(0).getString("main")

                withContext(Dispatchers.Main) {
                    weatherText.text = "Weather: $temp°C, $desc"
                    updateWeatherIcon(desc)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    weatherText.text = "Weather: Exception occurred"
                    weatherIcon.setImageResource(R.drawable.sun)
                }
            }
        }
    }


    private fun updateWeatherIcon(condition: String) {
        when (condition.lowercase(Locale.getDefault())) {
            "clear", "sunny" -> weatherIcon.setImageResource(R.drawable.sun)
            "clouds", "cloudy" -> weatherIcon.setImageResource(R.drawable.cloudy)
            "rain", "drizzle", "shower" -> weatherIcon.setImageResource(R.drawable.heavy_rain)
            "snow" -> weatherIcon.setImageResource(R.drawable.snow)
            "wind" -> weatherIcon.setImageResource(R.drawable.wind)
            else -> weatherIcon.setImageResource(R.drawable.sun)
        }
    }

    // --- PERMISSIONS ---
    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startLocationUpdates()
        } else {
            Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPause() {
        super.onPause()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    override fun onResume() {
        super.onResume()
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) startLocationUpdates()
    }
}
