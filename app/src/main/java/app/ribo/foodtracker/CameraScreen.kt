@file:OptIn(ExperimentalMaterial3Api::class)

package app.ribo.foodtracker

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.ConcurrentCamera
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@Composable
fun CameraScreen(node: NodeEntity? = null, onAccept: (String, String?, String?, Long) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val app = context.applicationContext as TrackerApplication
    val savedPrefs by app.cameraStore.flow.collectAsState(initial = null as CameraPrefs?)
    if (savedPrefs == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) { CircularProgressIndicator(color=LocalTokens.current.primary) }
        return
    }
    val prefs = savedPrefs!!
    val recentPhotos by app.db.dao().events().collectAsState(emptyList())
    var mode by remember { mutableStateOf(prefs.mode) }
    var countdownEnabled by remember { mutableStateOf(prefs.countdownEnabled) }
    var countdownSeconds by remember { mutableIntStateOf(prefs.countdownSeconds) }
    var lens by remember { mutableIntStateOf(if(prefs.mode == "Solo" && prefs.lensFacing == CameraSelector.LENS_FACING_FRONT) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK) }
    var flash by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var permission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    LaunchedEffect(Unit) { if (!permission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    if (!permission) {
        Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(16.dp), modifier=Modifier.padding(32.dp)) {
                Icon(Icons.Default.NoPhotography, null, tint=Color.White, modifier=Modifier.size(52.dp))
                Text("Camera permission is required", color=Color.White, style=MaterialTheme.typography.titleLarge)
                Text("Your photo stays in this app's private storage. No image is uploaded or analyzed.", color=Color.White.copy(alpha=.75f))
                RiboButton("Grant camera access", onClick={ permissionLauncher.launch(Manifest.permission.CAMERA) })
                TextButton(onClick=onClose) { Text("Close") }
            }
        }
        return
    }

    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var frontCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var concurrent by remember { mutableStateOf(false) }
    var allowConcurrent by remember { mutableStateOf(true) }
    var concurrentFailed by remember { mutableStateOf(false) }
    var cameraReady by remember { mutableStateOf(false) }
    var rearPath by remember { mutableStateOf<String?>(null) }
    var frontPath by remember { mutableStateOf<String?>(null) }
    var capturedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var review by remember { mutableStateOf(false) }
    var waitingForFront by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }
    var timer by remember { mutableIntStateOf(0) }
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var overlayScale by remember { mutableFloatStateOf(1f) }
    var overlayOffset by remember { mutableStateOf(IntOffset.Zero) }
    var expandedSelfie by remember { mutableStateOf(false) }
    val previewView = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val frontPreviewView = remember { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val scope = rememberCoroutineScope()

    LaunchedEffect(lens, flash, mode, review, allowConcurrent) {
        if (review) return@LaunchedEffect
        cameraReady = false
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                provider.unbindAll()
                concurrent = false; frontCapture = null
                fun imageUseCase() = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setFlashMode(flash).build()
                if (mode == "Duo" && allowConcurrent && lens == CameraSelector.LENS_FACING_BACK && provider.availableConcurrentCameraInfos.isNotEmpty()) {
                    val rearPreview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val selfiePreview = Preview.Builder().build().also { it.surfaceProvider = frontPreviewView.surfaceProvider }
                    val rearImage = imageUseCase(); val selfieImage = imageUseCase()
                    runCatching {
                        provider.bindToLifecycle(listOf(
                            ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_BACK_CAMERA, UseCaseGroup.Builder().addUseCase(rearPreview).addUseCase(rearImage).build(), lifecycleOwner),
                            ConcurrentCamera.SingleCameraConfig(CameraSelector.DEFAULT_FRONT_CAMERA, UseCaseGroup.Builder().addUseCase(selfiePreview).addUseCase(selfieImage).build(), lifecycleOwner)
                        ))
                        capture = rearImage; frontCapture = selfieImage; concurrent = true
                    }.onFailure { provider.unbindAll(); concurrent = false }
                }
                if (!concurrent) {
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val image = imageUseCase()
                    val selector = if(lens == CameraSelector.LENS_FACING_FRONT) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, image)
                    capture = image
                }
                cameraReady = true
                if (allowConcurrent) error = null
            }.onFailure { error = if (lens == CameraSelector.LENS_FACING_FRONT) "Front camera is unavailable on this device." else "Camera is unavailable."; cameraReady = false }
        }, ContextCompat.getMainExecutor(context))
    }
    DisposableEffect(Unit) { onDispose { runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() } } }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) copyUriToPhoto(context, uri)?.let { onAccept(it, null, null, System.currentTimeMillis()) }
    }
    LaunchedEffect(mode, countdownEnabled, countdownSeconds, lens) {
        app.cameraStore.save(CameraPrefs(mode,countdownEnabled,countdownSeconds,lens))
    }

    fun takePhoto() {
        val useCase = capture ?: return
        taking = true
        fun captureOne(image: ImageCapture, isFront: Boolean, startedConcurrent: Boolean) {
            val file = cameraPhoto(context)
            image.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    if (startedConcurrent && concurrentFailed) { file.delete(); return }
                    if (isFront) frontPath = file.absolutePath else { rearPath = file.absolutePath; capturedAt=System.currentTimeMillis() }
                    if (mode == "Duo" && !concurrent && !isFront) {
                        taking = false; waitingForFront = true; lens = CameraSelector.LENS_FACING_FRONT
                    } else if (mode == "Duo" && (frontPath == null || rearPath == null)) {
                        // Wait for the paired capture to finish.
                    } else {
                        taking = false; waitingForFront = false; review = true
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    taking = false; file.delete()
                    if (startedConcurrent) {
                        concurrentFailed = true; allowConcurrent = false; concurrent = false
                        rearPath = null; frontPath = null; lens = CameraSelector.LENS_FACING_BACK; waitingForFront = false
                        error = "Simultaneous Duo was unavailable. Tap the shutter for sequential capture."
                    } else error = "Capture failed: ${exception.message ?: "unknown error"}"
                }
            })
        }
        val startedConcurrent = mode == "Duo" && concurrent
        captureOne(useCase, mode == "Duo" && !concurrent && lens == CameraSelector.LENS_FACING_FRONT, startedConcurrent)
        if (startedConcurrent) frontCapture?.let { captureOne(it, true, true) }
    }
    fun shutter() {
        if (taking || timer > 0 || !cameraReady) return
        if (countdownEnabled) countdownJob = scope.launch {
            try { for(i in countdownSeconds downTo 1) { timer=i; delay(1000) }; timer=0; takePhoto() } finally { timer=0; countdownJob=null }
        } else takePhoto()
    }
    fun retake(which: String = "all") {
        if (which == "all" || which == "rear") rearPath?.let { File(it).delete() }.also { rearPath=null }
        if (which == "all" || which == "front") frontPath?.let { File(it).delete() }.also { frontPath=null }
        review=false; lens=if(which=="front") CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK; waitingForFront=which=="front"
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (review) {
            val main = rearPath ?: frontPath
            main?.let { path ->
                AsyncImageFit(path, Modifier.fillMaxSize())
                if (mode == "Duo" && frontPath != null) {
                    AsyncImageFit(frontPath!!, Modifier.align(Alignment.TopEnd).padding(18.dp).offset { overlayOffset }.size((150 * overlayScale).dp).clip(RoundedCornerShape(LocalTokens.current.prefs.buttonRadius.dp)).clickable { expandedSelfie=true }.pointerInput(Unit){detectTransformGestures{_,pan,zoom,_->overlayOffset+=IntOffset(pan.x.roundToInt(),pan.y.roundToInt());overlayScale=(overlayScale*zoom).coerceIn(.65f,2f)}})
                }
                if (expandedSelfie && frontPath != null) Box(Modifier.fillMaxSize().clickable{expandedSelfie=false}.background(Color.Black.copy(alpha=.92f)),Alignment.Center){AsyncImageFit(frontPath!!,Modifier.fillMaxWidth().fillMaxHeight(.8f));IconButton({expandedSelfie=false},Modifier.align(Alignment.TopEnd).padding(16.dp)){Icon(Icons.Default.Close,null,tint=Color.White)}}
            }
            Row(Modifier.align(Alignment.BottomCenter).padding(24.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ retake() }) { Text("Retake") }
                if(mode=="Duo") OutlinedButton({retake("front")}) { Text("Front") }
                RiboButton("Accept",onClick={
                    val final = if(mode=="Duo" && rearPath!=null && frontPath!=null) compositeDuo(context,rearPath!!,frontPath!!,overlayOffset,overlayScale) else main
                    final?.let { onAccept(it,rearPath,frontPath,capturedAt) }
                })
            }
        } else {
            AndroidView({previewView},Modifier.fillMaxSize())
            if (mode == "Duo" && concurrent) AndroidView({frontPreviewView},Modifier.align(Alignment.TopEnd).padding(top=64.dp,end=16.dp).size(130.dp,180.dp).clip(RoundedCornerShape(LocalTokens.current.prefs.radius.dp)))
            IconButton(onClick=onClose,modifier=Modifier.align(Alignment.TopStart).padding(12.dp)) { Icon(Icons.Default.Close,"Close camera",tint=Color.White) }
            Row(Modifier.align(Alignment.TopEnd).padding(8.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                IconButton({flash=when(flash){ImageCapture.FLASH_MODE_OFF->ImageCapture.FLASH_MODE_ON;ImageCapture.FLASH_MODE_ON->ImageCapture.FLASH_MODE_AUTO;else->ImageCapture.FLASH_MODE_OFF}}) { Icon(when(flash){ImageCapture.FLASH_MODE_ON->Icons.Default.FlashOn;ImageCapture.FLASH_MODE_AUTO->Icons.Default.FlashAuto;else->Icons.Default.FlashOff},"Flash",tint=Color.White) }
                IconButton({countdownEnabled=!countdownEnabled}) { Icon(if(countdownEnabled)Icons.Default.Timer else Icons.Default.TimerOff,"Countdown",tint=if(countdownEnabled)LocalTokens.current.primary else Color.White) }
                IconButton({lens=if(lens==CameraSelector.LENS_FACING_BACK)CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK},enabled=mode=="Solo") { Icon(Icons.Default.Cameraswitch,"Switch camera",tint=Color.White) }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom=28.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                if(waitingForFront) Text("Now take the front-camera photo",color=Color.White,fontWeight=FontWeight.Bold,modifier=Modifier.padding(bottom=10.dp))
                if(timer>0) {
                    Text(timer.toString(),color=Color.White,style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.Black)
                    TextButton({countdownJob?.cancel();timer=0}) { Text("Cancel countdown",color=Color.White) }
                }
                error?.let { Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.padding(12.dp).background(Color.Black.copy(alpha=.65f))) }
                val modeOffset by animateDpAsState(if(mode=="Duo") 82.dp else 0.dp,label="mode selector")
                Box(Modifier.width(168.dp).height(44.dp).background(Color.Black.copy(alpha=.45f),CircleShape).padding(4.dp)) {
                    Box(Modifier.offset { IntOffset(modeOffset.roundToPx(),0) }.width(80.dp).fillMaxHeight().background(LocalTokens.current.primary,CircleShape))
                    Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
                        listOf("Solo","Duo").forEach { item -> Box(Modifier.width(80.dp).fillMaxHeight().clickable{mode=item;rearPath=null;frontPath=null;waitingForFront=false;lens=CameraSelector.LENS_FACING_BACK}.semantics{contentDescription="$item camera mode ${if(mode==item)"selected" else "not selected"}";stateDescription=if(mode==item)"selected" else "not selected"},Alignment.Center) { Text(item,color=Color.White,fontWeight=if(mode==item)FontWeight.Bold else FontWeight.Normal) } }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal=28.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton({gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}) { Icon(Icons.Default.PhotoLibrary,"Choose photo",tint=Color.White,modifier=Modifier.size(32.dp)) }
                    Spacer(Modifier.weight(1f))
                    val pulse=animateFloatAsState(if(taking).84f else 1f,label="shutter").value
                    IconButton(onClick=::shutter,enabled=cameraReady&&!taking,modifier=Modifier.size(88.dp).scale(pulse).semantics{contentDescription="Capture photo"}) { Box(Modifier.size(78.dp).background(Color.White,CircleShape).padding(6.dp)){Box(Modifier.fillMaxSize().background(LocalTokens.current.primary,CircleShape))} }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(LocalTokens.current.cardShape).background(Color.White.copy(alpha=.15f)).clickable { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },Alignment.Center) {
                        recentPhotos.firstOrNull { it.photoPath != null }?.photoPath?.let { AsyncImageFit(it,Modifier.fillMaxSize()) }
                            ?: Icon(Icons.Default.CameraAlt,null,tint=Color.White)
                    }
                }
                if(countdownEnabled) Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(top=8.dp)) { Text("Countdown",color=Color.White);Spacer(Modifier.width(8.dp));listOf(3,5,10).forEach{s->FilterChip(countdownSeconds==s,{countdownSeconds=s},label={Text("${s}s")},colors=FilterChipDefaults.filterChipColors(labelColor=Color.White))}}
                Text(node?.name ?: "Choose where to save it next",color=Color.White.copy(alpha=.8f),style=MaterialTheme.typography.labelLarge,modifier=Modifier.padding(top=4.dp))
            }
        }
    }
}

@Composable private fun AsyncImageFit(path:String,modifier:Modifier){ Image(rememberAsyncImagePainter(File(path)),null,modifier,contentScale=ContentScale.Crop) }
private fun cameraPhoto(context:Context)=File(File(context.filesDir,"photos").apply{mkdirs()},"capture-${System.currentTimeMillis()}.jpg")
private fun copyUriToPhoto(context:Context,uri:Uri)=runCatching { val out=cameraPhoto(context);context.contentResolver.openInputStream(uri)?.use{i->FileOutputStream(out).use{i::copyTo}};out.absolutePath }.getOrNull()
private fun rotatedBitmap(path:String):Bitmap { val source=BitmapFactory.decodeFile(path);val orientation=ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);val angle=when(orientation){ExifInterface.ORIENTATION_ROTATE_90->90f;ExifInterface.ORIENTATION_ROTATE_180->180f;ExifInterface.ORIENTATION_ROTATE_270->270f;else->0f};return if(angle==0f)source else Bitmap.createBitmap(source,0,0,source.width,source.height,Matrix().apply{postRotate(angle)},true) }
private fun compositeDuo(context:Context,rear:String,front:String,offset:IntOffset,scale:Float):String { val main=rotatedBitmap(rear);val selfie=rotatedBitmap(front);val out=Bitmap.createBitmap(main.width,main.height,Bitmap.Config.ARGB_8888);val canvas=Canvas(out);canvas.drawBitmap(main,0f,0f,null);val side=(main.width*.3f*scale).toInt().coerceAtMost(main.width);val top=(side*selfie.height.toFloat()/selfie.width).toInt();val x=(main.width-side- main.width*.04f + offset.x*main.width/400f).coerceIn(0f,(main.width-side).toFloat());val y=(main.height*.04f+offset.y*main.height/700f).coerceIn(0f,(main.height-top).toFloat());val paint=Paint(Paint.ANTI_ALIAS_FLAG);canvas.drawBitmap(selfie,null,RectF(x,y,x+side,y+top),paint);val file=cameraPhoto(context);FileOutputStream(file).use{out.compress(Bitmap.CompressFormat.JPEG,92,it)};return file.absolutePath }
