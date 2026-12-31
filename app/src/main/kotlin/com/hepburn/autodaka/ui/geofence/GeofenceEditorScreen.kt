package com.hepburn.autodaka.ui.geofence

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.viewinterop.AndroidView
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.MapView
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.Circle
import com.amap.api.maps.model.CircleOptions
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polygon
import com.amap.api.maps.model.PolygonOptions
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.geofence.GeoPoint
import com.hepburn.autodaka.geofence.Geofence
import com.hepburn.autodaka.geofence.GeofenceStore
import com.hepburn.autodaka.location.LocationTiers
import com.hepburn.autodaka.location.LocationTracker
import com.hepburn.autodaka.location.OneShotLocation
import com.hepburn.autodaka.map.AmapPrivacy
import com.hepburn.autodaka.map.AmapWebGeocoder
import com.hepburn.autodaka.ui.LocalNavBarVisible
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val SHAPE_CIRCLE = "circle"
private const val SHAPE_POLYGON = "polygon"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeofenceEditorScreen(
  initial: Geofence?,
  onBack: () -> Unit,
  onSaved: () -> Unit,
) {
  val context = LocalContext.current
  val store = remember { GeofenceStore(context) }

  // 地图编辑占满全屏，先收起底部胶囊
  val navVisible = LocalNavBarVisible.current
  DisposableEffect(Unit) {
    navVisible.value = false
    onDispose { navVisible.value = true }
  }

  val initialPolygon = initial?.isPolygon == true
  var name by rememberSaveable { mutableStateOf(initial?.name ?: "公司") }
  var shape by rememberSaveable {
    mutableStateOf(if (initialPolygon) SHAPE_POLYGON else SHAPE_CIRCLE)
  }
  var radius by rememberSaveable { mutableStateOf(initial?.radiusMeters?.toFloat() ?: 100f) }
  var centerLat by rememberSaveable { mutableStateOf(if (initialPolygon) null else initial?.latitude) }
  var centerLng by rememberSaveable { mutableStateOf(if (initialPolygon) null else initial?.longitude) }
  var points by remember { mutableStateOf(initial?.polygon ?: emptyList()) }
  var message by remember { mutableStateOf<String?>(null) }
  var query by rememberSaveable { mutableStateOf("") }
  var panelExpanded by rememberSaveable { mutableStateOf(true) }

  val center: LatLng? = remember(centerLat, centerLng) {
    if (centerLat != null && centerLng != null) LatLng(centerLat!!, centerLng!!) else null
  }

  var circle by remember { mutableStateOf<Circle?>(null) }
  var centerMarker by remember { mutableStateOf<Marker?>(null) }
  var polygon by remember { mutableStateOf<Polygon?>(null) }
  var guide by remember { mutableStateOf<Polygon?>(null) }
  // 固定时间打卡范围 = 围栏 + 外扩距离，在地图上用淡色边框 + 极淡填充示意（只做参考）
  val expandMeters = remember { AppSettings.fixedTimeExpandMeters(context).toDouble() }
  var vertexMarkers by remember { mutableStateOf<List<Marker>>(emptyList()) }
  var currentMarker by remember { mutableStateOf<Marker?>(null) }
  var currentLatLng by remember { mutableStateOf<LatLng?>(null) }
  // 新建围栏时镜头跟随真实位置；编辑已有围栏时保持原视角
  var follow by remember { mutableStateOf(initial == null) }
  var didInitialZoom by remember { mutableStateOf(false) }

  val scope = rememberCoroutineScope()
  val mainHandler = remember { Handler(Looper.getMainLooper()) }
  val mapView = remember {
    AmapPrivacy.init(context)
    MapView(context).apply { onCreate(null) }
  }
  val aMap = mapView.map

  fun moveTo(ll: LatLng, zoom: Float? = null) {
    if (zoom != null) {
      aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ll, zoom))
    } else {
      aMap.moveCamera(CameraUpdateFactory.newLatLng(ll))
    }
  }

  DisposableEffect(Unit) {
    mapView.onResume()
    onDispose {
      mapView.onPause()
      mapView.onDestroy()
    }
  }

  // 持续定位：当前位置图钉跟着真实位置走；没有选点时镜头跟随
  val tracker = remember {
    LocationTracker(
      context,
      onLocation = { lat, lng, _ ->
        mainHandler.post {
          val ll = LatLng(lat, lng)
          currentLatLng = ll
          if (follow) {
            val zoom = if (didInitialZoom) null else 16f
            didInitialZoom = true
            moveTo(ll, zoom)
          }
        }
      },
      onError = { _, _ -> },
    )
  }
  DisposableEffect(tracker) {
    tracker.start(LocationTiers.MAP)
    onDispose { tracker.stop() }
  }

  LaunchedEffect(currentLatLng) {
    val ll = currentLatLng ?: return@LaunchedEffect
    val marker = currentMarker
    if (marker == null) {
      currentMarker = aMap.addMarker(
        MarkerOptions()
          .position(ll)
          .title("当前位置")
          .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
          .zIndex(2f)
      )
    } else {
      marker.position = ll
    }
  }

  DisposableEffect(aMap) {
    aMap.setOnMapClickListener { ll ->
      follow = false
      if (shape == SHAPE_CIRCLE) {
        centerLat = ll.latitude
        centerLng = ll.longitude
      } else {
        points = points + GeoPoint(ll.latitude, ll.longitude)
      }
    }
    aMap.setOnMapTouchListener { follow = false }
    aMap.setOnMarkerDragListener(object : AMap.OnMarkerDragListener {
      override fun onMarkerDragStart(marker: Marker) {}
      override fun onMarkerDrag(marker: Marker) {}
      override fun onMarkerDragEnd(marker: Marker) {
        val index = vertexMarkers.indexOfFirst { it === marker }
        if (index in points.indices) {
          points = points.toMutableList().also {
            it[index] = GeoPoint(marker.position.latitude, marker.position.longitude)
          }
        }
      }
    })
    onDispose { }
  }

  LaunchedEffect(shape, center, radius) {
    if (shape != SHAPE_CIRCLE) {
      circle?.remove()
      circle = null
      centerMarker?.remove()
      centerMarker = null
      return@LaunchedEffect
    }
    val c = center
    if (c == null) {
      circle?.remove()
      circle = null
      centerMarker?.remove()
      centerMarker = null
      return@LaunchedEffect
    }
    val existing = circle
    if (existing == null) {
      circle = aMap.addCircle(
        CircleOptions()
          .center(c)
          .radius(radius.toDouble())
          .strokeWidth(4f)
          .strokeColor(0xFF1565C0.toInt())
          .fillColor(0x331565C0)
      )
    } else {
      existing.center = c
      existing.radius = radius.toDouble()
    }
    val marker = centerMarker
    if (marker == null) {
      centerMarker = aMap.addMarker(MarkerOptions().position(c).title("围栏中心"))
    } else {
      marker.position = c
    }
  }

  LaunchedEffect(shape, points) {
    if (shape != SHAPE_POLYGON) {
      polygon?.remove()
      polygon = null
      vertexMarkers.forEach { it.remove() }
      vertexMarkers = emptyList()
      return@LaunchedEffect
    }
    val latLngs = points.map { LatLng(it.latitude, it.longitude) }
    val existing = polygon
    if (latLngs.size < 3) {
      existing?.remove()
      polygon = null
    } else if (existing == null) {
      polygon = aMap.addPolygon(
        PolygonOptions()
          .addAll(latLngs)
          .strokeWidth(4f)
          .strokeColor(0xFF1565C0.toInt())
          .fillColor(0x331565C0)
      )
    } else {
      existing.points = latLngs
    }
    vertexMarkers.forEach { it.remove() }
    vertexMarkers = latLngs.map { ll ->
      aMap.addMarker(
        MarkerOptions()
          .position(ll)
          .draggable(true)
          .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE))
          .title("顶点")
          .zIndex(1f)
      )
    }
  }

  // 固定时间打卡范围的示意圈：圆形围栏用「半径 + 外扩」，多边形按质心向外推「外扩」米
  LaunchedEffect(shape, center, radius, points) {
    guide?.remove()
    guide = null
    val ring: List<LatLng> = when {
      shape == SHAPE_CIRCLE && center != null && radius > 0f ->
        circleRing(center, radius.toDouble() + expandMeters)
      shape == SHAPE_POLYGON && points.size >= 3 -> expandedPolygon(points, expandMeters)
      else -> emptyList()
    }
    if (ring.size >= 3) {
      // 用「淡色边框 + 极淡填充」画，比 2px 虚线在真机上清楚得多
      guide = aMap.addPolygon(
        PolygonOptions()
          .addAll(ring)
          .strokeWidth(2f)
          .strokeColor(0xCC1565C0.toInt())
          .fillColor(0x141565C0)
          .zIndex(1f)
      )
    }
  }

  LaunchedEffect(Unit) {
    if (initial != null) {
      didInitialZoom = true
      follow = false
      moveTo(LatLng(initial.latitude, initial.longitude), 16f)
    }
  }

  /** 删除当前选点（圆形中心），并回到真实位置。 */
  fun returnToCurrent() {
    if (shape == SHAPE_CIRCLE) {
      centerLat = null
      centerLng = null
      message = null
    }
    follow = true
    OneShotLocation.request(
      context,
      onResult = { lat, lng ->
        mainHandler.post {
          val ll = LatLng(lat, lng)
          currentLatLng = ll
          follow = true
          didInitialZoom = true
          moveTo(ll, 17f)
        }
      },
      onFail = { reason -> mainHandler.post { message = "定位失败：$reason" } },
    )
  }

  fun searchPlace() {
    val q = query.trim()
    Log.i("AutodakaGeo", "search query='$q'")
    if (q.isEmpty()) {
      message = "请输入要搜索的地点"
      return
    }
    scope.launch {
      message = "搜索中…"
      val result = withContext(Dispatchers.IO) { AmapWebGeocoder.search(context, q) }
      when (result) {
        is AmapWebGeocoder.Result.Found -> {
          val ll = result.latLng
          follow = false
          if (shape == SHAPE_CIRCLE) {
            centerLat = ll.latitude
            centerLng = ll.longitude
          }
          didInitialZoom = true
          moveTo(ll, 17f)
          message = "已定位到：${result.address}"
        }
        is AmapWebGeocoder.Result.Failed -> message = result.reason
      }
    }
  }

  ImmersivePage(
    enableBounce = false,
    // 地图页的标题条留一点透明度，地图从底下透出来
    headerScrimAlpha = 0.80f,
    header = {
      ImmersiveHeader(
        title = if (initial == null) "新增围栏" else "编辑围栏",
        onBack = onBack,
      )
    },
  ) { topInset ->
    BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
      // 面板最多占 62% 高度，保证地图始终有可用区域
      val panelMaxHeight = maxHeight * 0.62f

      // 地图铺满整屏：面板浮在地图上，半透明时透出的是地图而不是主页背景
      AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

      // 回到当前位置固定在右上角，不随面板收起/展开移动
      SmallFloatingActionButton(
        onClick = { returnToCurrent() },
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(top = topInset + 8.dp, end = 12.dp),
      ) {
        Icon(Icons.Filled.MyLocation, contentDescription = "回到当前位置")
      }

      if (panelExpanded) {
        GeofenceSheet(
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
          maxHeight = panelMaxHeight,
          title = "调整围栏",
          onCollapse = { panelExpanded = false },
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = shape == SHAPE_CIRCLE,
              onClick = { shape = SHAPE_CIRCLE },
              label = { Text("圆形") },
            )
            FilterChip(
              selected = shape == SHAPE_POLYGON,
              onClick = { shape = SHAPE_POLYGON },
              label = { Text("多边形") },
            )
          }
          if (shape == SHAPE_CIRCLE) {
            Text(
              "点击地图选择中心点；点右上角定位按钮回到当前位置（会清除已选中心）。",
              style = MaterialTheme.typography.bodySmall,
            )
          } else {
            Text(
              "点击地图添加顶点，拖动顶点可微调形状，至少 3 个点。",
              style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
              TextButton(
                enabled = points.isNotEmpty(),
                onClick = { points = points.dropLast(1) },
              ) { Text("撤销上一个点") }
              TextButton(
                enabled = points.isNotEmpty(),
                onClick = { points = emptyList() },
              ) { Text("清空") }
              Text("已选 ${points.size} 个点", style = MaterialTheme.typography.bodySmall)
            }
          }
          Text(
            "地图上的淡色范围＝固定时间打卡范围（围栏外扩 ${expandMeters.toInt()} 米，在设置里可改）；缩小地图可看到完整一圈",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜索地点") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = MaterialTheme.shapes.small, onClick = { searchPlace() }) { Text("搜索") }
          }
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (shape == SHAPE_CIRCLE) {
            Text("半径：${radius.toInt()} 米", style = MaterialTheme.typography.bodyMedium)
            Slider(
              value = radius,
              onValueChange = { radius = it },
              valueRange = 50f..1000f,
              steps = 18,
            )
          }
          message?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
              shape = MaterialTheme.shapes.extraLarge,
              onClick = {
                if (name.isBlank()) {
                  message = "请填写名称"
                  return@Button
                }
                val fence = if (shape == SHAPE_CIRCLE) {
                  val c = center
                  if (c == null) {
                    message = "请先在地图上选择中心点"
                    return@Button
                  }
                  Geofence(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    name = name.trim(),
                    latitude = c.latitude,
                    longitude = c.longitude,
                    radiusMeters = radius.toDouble(),
                    enabled = initial?.enabled ?: true,
                  )
                } else {
                  if (points.size < 3) {
                    message = "多边形至少需要 3 个顶点"
                    return@Button
                  }
                  Geofence(
                    id = initial?.id ?: UUID.randomUUID().toString(),
                    name = name.trim(),
                    latitude = points.sumOf { it.latitude } / points.size,
                    longitude = points.sumOf { it.longitude } / points.size,
                    radiusMeters = 0.0,
                    enabled = initial?.enabled ?: true,
                    polygon = points.toList(),
                  )
                }
                val others = store.load().filter { it.id != fence.id }
                store.save((others + fence).take(5))
                onSaved()
              },
              modifier = Modifier.weight(1f),
            ) { Text("保存") }
            Button(shape = MaterialTheme.shapes.small, onClick = onBack, modifier = Modifier.weight(1f)) { Text("取消") }
          }
        }
      } else {
        GlassCard(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(16.dp),
          surfaceAlpha = 0.94f,
        ) {
          TextButton(onClick = { panelExpanded = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
            Text("展开设置")
          }
        }
      }
    }
  }

}


/**
 * 围栏编辑的底部面板：贴底、顶部圆角；标题固定，只有下面的表单滚动。
 * 面板略微透明，透出的是面板底下的地图；
 * 底色用固定浓度，不受全局「卡片不透明度」影响。按住顶部把手往下拖可以收起。
 */
@Composable
private fun GeofenceSheet(
  modifier: Modifier = Modifier,
  maxHeight: Dp,
  title: String,
  onCollapse: () -> Unit,
  content: @Composable ColumnScope.() -> Unit,
) {
  var drag by remember { mutableFloatStateOf(0f) }
  val scope = rememberCoroutineScope()
  val collapseThreshold = with(LocalDensity.current) { 72.dp.toPx() }

  fun settleBack() {
    scope.launch {
      animate(drag, 0f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f)) { v, _ ->
        drag = v
      }
      drag = 0f
    }
  }

  Box(modifier = modifier.offset { IntOffset(0, drag.roundToInt()) }) {
    GlassCard(
      modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
      shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
      surfaceAlpha = 0.94f,
    ) {
      Column(Modifier.navigationBarsPadding()) {
        Column(
          Modifier
            .fillMaxWidth()
            .pointerInput(collapseThreshold) {
              detectVerticalDragGestures(
                onDragEnd = {
                  if (drag > collapseThreshold) {
                    drag = 0f
                    onCollapse()
                  } else {
                    settleBack()
                  }
                },
                onDragCancel = { settleBack() },
              ) { change, dy ->
                change.consume()
                // 往上拖只给一点点跟手，往下拖收起
                drag = (drag + dy).coerceAtLeast(-24f)
              }
            }
            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        ) {
          Box(
            Modifier
              .align(Alignment.CenterHorizontally)
              .width(36.dp)
              .height(4.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
          )
          Spacer(Modifier.height(6.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onCollapse) {
              Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "收起")
            }
          }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          content = content,
        )
      }
    }
  }
}

/** 以 [center] 为圆心、[radiusMeters] 为半径的一圈坐标（经度按纬度缩放，近似为正圆）。 */
private fun circleRing(center: LatLng, radiusMeters: Double, segments: Int = 96): List<LatLng> {
  val mPerLat = 110_540.0
  val mPerLon = 111_320.0 * kotlin.math.cos(Math.toRadians(center.latitude))
  return (0 until segments).map { i ->
    val angle = 2.0 * Math.PI * i / segments
    LatLng(
      center.latitude + radiusMeters * kotlin.math.sin(angle) / mPerLat,
      center.longitude + radiusMeters * kotlin.math.cos(angle) / mPerLon,
    )
  }
}

/** 把多边形各顶点沿「质心 → 顶点」方向向外推 [expandMeters] 米，作为外扩范围的示意。 */
private fun expandedPolygon(points: List<GeoPoint>, expandMeters: Double): List<LatLng> {
  if (points.size < 3) return emptyList()
  val cLat = points.map { it.latitude }.average()
  val cLng = points.map { it.longitude }.average()
  val mPerLat = 110_540.0
  val mPerLon = 111_320.0 * kotlin.math.cos(Math.toRadians(cLat))
  return points.map { p ->
    val dx = (p.longitude - cLng) * mPerLon
    val dy = (p.latitude - cLat) * mPerLat
    val len = kotlin.math.hypot(dx, dy)
    if (len < 1.0) {
      LatLng(p.latitude, p.longitude)
    } else {
      val scale = (len + expandMeters) / len
      LatLng(cLat + dy * scale / mPerLat, cLng + dx * scale / mPerLon)
    }
  }
}
