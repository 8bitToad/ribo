@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.ribo.foodtracker

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

private sealed class Tab(val route: String, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    data object Home: Tab("home", "Home", Icons.Default.Home)
    data object Categories: Tab("categories", "Categories", Icons.Default.AccountTree)
    data object Gallery: Tab("gallery", "Gallery", Icons.Default.Collections)
    data object Statistics: Tab("statistics", "Statistics", Icons.Default.BarChart)
    data object History: Tab("history", "History", Icons.Default.History)
    data object Appearance: Tab("appearance", "Appearance", Icons.Default.Palette)
}
@Composable
fun TrackerApp(vm: TrackerViewModel) {
    val nav=rememberNavController();val entry by nav.currentBackStackEntryAsState();val current=entry?.destination?.route
    val cameraOpen=current=="camera"||current.orEmpty().startsWith("camera/")
    var settingsTaps by remember{mutableIntStateOf(0)};var showHeart by remember{mutableStateOf(false)}
    val t=LocalTokens.current
    Scaffold(
        modifier=Modifier.background(riboBrush(1)),containerColor=Color.Transparent,contentColor=t.text,
        topBar={if(!cameraOpen)CenterAlignedTopAppBar(title={Text(if(current==Tab.Appearance.route)"Appearance"else if(current==Tab.Gallery.route)"Gallery"else"Ribo",fontWeight=FontWeight.Bold)},navigationIcon={if(current==Tab.Home.route)IconButton({nav.navigate(Tab.Categories.route){launchSingleTop=true}}){Icon(Icons.Default.AccountTree,"Manage categories")}},colors=TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor=Color.Transparent,titleContentColor=t.text,actionIconContentColor=t.text),actions={IconButton({settingsTaps++;if(settingsTaps>=10){settingsTaps=0;showHeart=true}else nav.navigate(Tab.Appearance.route){launchSingleTop=true}}){Icon(Icons.Default.Settings,"Appearance settings")}})},
        bottomBar={if(!cameraOpen)NavigationBar(containerColor=t.surface,contentColor=t.text,modifier=Modifier.padding(8.dp).clip(t.navShape)){
            @Composable fun item(tab:Tab){NavigationBarItem(selected=current==tab.route,onClick={nav.navigate(tab.route){popUpTo(Tab.Home.route);launchSingleTop=true}},icon={Icon(tab.icon,tab.title)},label={Text(tab.title)},colors=NavigationBarItemDefaults.colors(selectedIconColor=t.onPrimary,selectedTextColor=t.primary,indicatorColor=t.primary,unselectedIconColor=t.mutedText,unselectedTextColor=t.mutedText))}
            item(Tab.Home);item(Tab.Gallery)
            NavigationBarItem(selected=current=="camera",onClick={nav.navigate("camera")},icon={Box(Modifier.size(52.dp).background(t.primary,androidx.compose.foundation.shape.CircleShape),Alignment.Center){Icon(Icons.Default.CameraAlt,"Camera",tint=t.onPrimary,modifier=Modifier.size(28.dp))}},label={Text("Camera")},alwaysShowLabel=false,colors=NavigationBarItemDefaults.colors(selectedIconColor=t.onPrimary,selectedTextColor=t.primary,indicatorColor=Color.Transparent,unselectedIconColor=t.onPrimary,unselectedTextColor=t.primary))
            item(Tab.Statistics);item(Tab.History)
        }}
    ){padding->NavHost(nav,Tab.Home.route,Modifier.padding(padding)){
        composable(Tab.Home.route){HomeScreen(vm,nav)};composable(Tab.Categories.route){CategoriesScreen(vm)}
        composable(Tab.Statistics.route){StatisticsScreen(vm)};composable(Tab.History.route){HistoryScreen(vm)};composable(Tab.Appearance.route){AppearanceScreen(vm)}
        composable(Tab.Gallery.route){GlobalGalleryScreen(vm)}
        composable("camera"){CameraScreen(onAccept={photo,rear,front,capturedAt->vm.stagePhoto(PendingPhoto(photo,rear,front,capturedAt,null,true));nav.navigate("save-photo")},onClose={nav.popBackStack()})}
        composable("save-photo"){SavePhotoScreen(vm,nav)}
        composable("gallery/{nodeId}",arguments=listOf(navArgument("nodeId"){type=NavType.LongType})){back->val id=back.arguments?.getLong("nodeId")?:0L;ProductGalleryScreen(vm,id,nav)}
        composable("camera/{nodeId}",arguments=listOf(navArgument("nodeId"){type=NavType.LongType})){back->
            val nodeId=back.arguments?.getLong("nodeId")?:0L;val nodes by vm.nodes.collectAsState()
            nodes.find{it.id==nodeId}?.let{node->CameraScreen(node,onAccept={photo,rear,front,capturedAt->vm.stagePhoto(PendingPhoto(photo,rear,front,capturedAt,node.id,true));nav.navigate("save-photo");},onClose={nav.popBackStack()})}
        }
    }}
    if(showHeart) AlertDialog(onDismissRequest={showHeart=false},title={Text("For the people who make Ribo")},text={Icon(Icons.Default.Favorite,"Heart",tint=t.primary,modifier=Modifier.fillMaxWidth().height(100.dp))},confirmButton={TextButton({showHeart=false}){Text("Close")}})
}


@Composable
private fun EmptyState(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment=Alignment.CenterHorizontally) {
        Icon(Icons.Default.Inventory2, null, tint=LocalTokens.current.primary, modifier=Modifier.size(54.dp)); Spacer(Modifier.height(12.dp))
        Text(title, style=MaterialTheme.typography.titleMedium); Text(detail, color=MaterialTheme.colorScheme.onSurface.copy(alpha=.65f), textAlign=TextAlign.Center)
    }
}
@Composable
private fun HomeScreen(vm: TrackerViewModel, nav: NavHostController) {
    val nodes by vm.nodes.collectAsState();val events by vm.events.collectAsState();val context=LocalContext.current
    var captureNode by remember{mutableStateOf<Long?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->val node=captureNode;if(uri!=null&&node!=null)copyIntoPrivate(context,uri)?.let{vm.stagePhoto(PendingPhoto(it,destinationId=node));nav.navigate("save-photo")};captureNode=null}
    val expanded=remember{mutableStateMapOf<Long,Boolean>()};val roots=nodes.filter{it.parentId==null};val counts=events.groupingBy{it.nodeId}.eachCount()
    LazyColumn(Modifier.fillMaxSize().padding(LocalTokens.current.horizontal),verticalArrangement=Arrangement.spacedBy(LocalTokens.current.vertical)){
        item{Text("Your collection",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("Everything you track, organized in one compact view.",color=LocalTokens.current.mutedText)}
        if(roots.isEmpty())item{RiboCard{EmptyState("Build your collection","Create your own categories, nested groups, products, and flavors.")}}
        items(roots,key={it.id}){root->HomeNode(root,nodes,counts,events,expanded,0,{node->captureNode=node.id;picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},{node->nav.navigate("camera/${node.id}")},{node->nav.navigate("gallery/${node.id}")},vm::record,vm::decrement)}
        if(events.isNotEmpty())item{RiboCard{Text("Recent activity",style=MaterialTheme.typography.titleMedium);events.take(4).forEach{event->Row(Modifier.padding(top=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){Text(nodes.find{it.id==event.nodeId}?.name?:"Deleted item",Modifier.weight(1f));Text(shortDate(event.timestamp),color=LocalTokens.current.primary)}}}}
    }
}
@Composable private fun HomeNode(node:NodeEntity,nodes:List<NodeEntity>,counts:Map<Long,Int>,events:List<EventEntity>,expanded:SnapshotStateMap<Long,Boolean>,level:Int,onAddPhoto:(NodeEntity)->Unit,onCamera:(NodeEntity)->Unit,onGallery:(NodeEntity)->Unit,onIncrement:(Long,String?,Long,String?,String?)->Unit,onDecrement:(Long)->Unit){
    val children=nodes.filter{it.parentId==node.id};val open=expanded[node.id]?:false;val count=descendantCount(node,nodes,counts)
    RiboCard(Modifier.padding(start=(level*10).dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            if(children.isNotEmpty())IconButton({expanded[node.id]=!open},modifier=Modifier.semantics{contentDescription=if(open)"Collapse ${node.name}" else "Expand ${node.name}"}){Icon(if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)}else Icon(Icons.Default.LocalCafe,null,tint=LocalTokens.current.primary,modifier=Modifier.padding(horizontal=12.dp))
            Column(Modifier.weight(1f).clickable{if(children.isNotEmpty())expanded[node.id]=!open}){Text(node.name,fontWeight=if(node.isProduct)FontWeight.SemiBold else FontWeight.Bold);if(!node.isProduct)Text("${children.size} items",style=MaterialTheme.typography.bodySmall,color=LocalTokens.current.mutedText)}
            Text(count.toString(),fontWeight=FontWeight.Bold,color=LocalTokens.current.primary)
            IconButton({onGallery(node)}){Icon(Icons.Default.Collections,"Open gallery")}
            if(node.isProduct){Spacer(Modifier.width(4.dp));FilledIconButton({onDecrement(node.id)},enabled=count>0){Icon(Icons.Default.Remove,"Remove latest")};RiboButton("+1",onClick={onIncrement(node.id,null,System.currentTimeMillis(),null,null)});}
            IconButton({onCamera(node)}){Icon(Icons.Default.CameraAlt,"Take photo")};IconButton({onAddPhoto(node)}){Icon(Icons.Default.AddPhotoAlternate,"Add photo")}}
        }
    AnimatedVisibility(open,enter=expandVertically(),exit=shrinkVertically()){Column{children.forEach{HomeNode(it,nodes,counts,events,expanded,level+1,onAddPhoto,onCamera,onGallery,onIncrement,onDecrement)}}}
}

private data class NodeDraft(val parent: Long?, val product: Boolean, val existing: NodeEntity?=null)
@Composable
private fun CategoriesScreen(vm: TrackerViewModel) {
    val nodes by vm.nodes.collectAsState(); var draft by remember { mutableStateOf<NodeDraft?>(null) }; var deleting by remember { mutableStateOf<NodeEntity?>(null) }
    val expanded=remember { mutableStateMapOf<Long,Boolean>() }
    LazyColumn(Modifier.fillMaxSize().padding(LocalTokens.current.horizontal), verticalArrangement=Arrangement.spacedBy(4.dp)) {
        item { Row(verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)){Text("Your categories",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);Text("Tap to expand. Add unlimited nested groups.")} ; RiboButton("+ Category",onClick={draft=NodeDraft(null,false)}) } }
        if(nodes.none{it.parentId==null}) item { RiboCard { EmptyState("Build your own tree","Categories can contain groups, products, and flavors.") } }
        items(nodes.filter{it.parentId==null}) { node -> NodeTree(node,nodes,expanded,0,{expanded[it]=!(expanded[it]?:false)},onAdd={p,prod->draft=NodeDraft(p,prod)},onRename={draft=NodeDraft(it.parentId,it.isProduct,it)},onDelete={deleting=it}) }
    }
    draft?.let { d -> NameDialog(if(d.existing!=null) "Rename" else if(d.product) "Add product or flavor" else "Add category", d.existing?.name.orEmpty(), onDismiss={draft=null}) { name -> if(d.existing==null) vm.addNode(name,d.parent,d.product) else vm.rename(d.existing.id,name); draft=null } }
    deleting?.let { node ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${node.name}?") },
            text = { Text("All nested items and their consumption history will also be deleted.") },
            confirmButton = { TextButton({ vm.delete(node); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ deleting = null }) { Text("Cancel") } }
        )
    }
}
@Composable private fun NodeTree(node:NodeEntity,nodes:List<NodeEntity>,expanded:SnapshotStateMap<Long,Boolean>,level:Int,onToggle:(Long)->Unit,onAdd:(Long,Boolean)->Unit,onRename:(NodeEntity)->Unit,onDelete:(NodeEntity)->Unit) {
    val children=nodes.filter{it.parentId==node.id}; val isOpen=expanded[node.id]?:false
    RiboCard(Modifier.padding(start=(level*14).dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            if (!node.isProduct) IconButton(onClick = { onToggle(node.id) }, modifier=Modifier.semantics{contentDescription=if(isOpen)"Collapse ${node.name}" else "Expand ${node.name}"}) { Icon(if(isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null) } else Icon(Icons.Default.LocalCafe, null, tint=LocalTokens.current.primary, modifier=Modifier.width(40.dp))
            Column(Modifier.weight(1f).clickable{if(!node.isProduct)onToggle(node.id)}){Text(node.name,fontWeight=if(node.isProduct)FontWeight.SemiBold else FontWeight.Bold);Text(if(node.isProduct)"Product / flavor" else "${children.size} items",style=MaterialTheme.typography.bodySmall)}
            if(!node.isProduct){IconButton({onAdd(node.id,false)}){Icon(Icons.Default.CreateNewFolder,"Add subcategory")};IconButton({onAdd(node.id,true)}){Icon(Icons.Default.AddShoppingCart,"Add product")}}
            IconButton({onRename(node)}){Icon(Icons.Default.Edit,"Rename")};IconButton({onDelete(node)}){Icon(Icons.Default.Delete,"Delete")}
        }
    }
    if(isOpen) children.forEach { NodeTree(it,nodes,expanded,level+1,onToggle,onAdd,onRename,onDelete) }
}
@Composable private fun NameDialog(title:String, initial:String, onDismiss:()->Unit, onSave:(String)->Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text=it }, singleLine=true, label={ Text("Name") }) },
        confirmButton = { Button({ onSave(text) }, enabled=text.isNotBlank()) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable private fun StatisticsScreen(vm:TrackerViewModel) {
    val nodes by vm.nodes.collectAsState();val events by vm.events.collectAsState();var period by remember{mutableStateOf(Period.WEEK)};var offset by remember{mutableIntStateOf(0)}
    var gallery by remember{mutableStateOf<List<EventEntity>?>(null)};var galleryIndex by remember{mutableIntStateOf(0)}
    val range=rangeFor(period,offset);val filtered=events.filter{it.timestamp in range.start until range.end}
    val products=nodes.filter{it.isProduct};val counts=filtered.groupingBy{it.nodeId}.eachCount();val total=filtered.size
    LazyColumn(Modifier.fillMaxSize().padding(LocalTokens.current.horizontal),verticalArrangement=Arrangement.spacedBy(LocalTokens.current.vertical)){
        item{Row(verticalAlignment=Alignment.CenterVertically){Text("Statistics",Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold);IconButton({offset--}){Icon(Icons.Default.ChevronLeft,"Previous")};IconButton({if(offset<0)offset++},enabled=offset<0){Icon(Icons.Default.ChevronRight,"Next")}};Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Period.values().forEach{p->FilterChip(period==p,{period=p;offset=0},label={Text(p.label)})}}}
        item{RiboCard{Text(range.label,color=LocalTokens.current.primary);Text("$total",style=MaterialTheme.typography.displaySmall,fontWeight=FontWeight.Bold);Text("${period.label.lowercase()}ly consumptions");if(total>0)Text(summaryText(products,counts,period.label.lowercase()),Modifier.padding(top=8.dp))else Text("No entries in this period.")}}
        nodes.filter{it.parentId==null}.forEach{root->item(key="root${root.id}"){StatNode(root,nodes,counts,filtered,0){photos,index->gallery=photos;galleryIndex=index}}}
    }
    gallery?.let{photos->if(photos.isNotEmpty())PhotoGalleryDialog(photos,galleryIndex,{galleryIndex=it},{gallery=null},nodes)}
}
@Composable private fun StatNode(node:NodeEntity,nodes:List<NodeEntity>,counts:Map<Long,Int>,events:List<EventEntity>,level:Int,onPhoto:(List<EventEntity>,Int)->Unit){
    val children=nodes.filter{it.parentId==node.id};var open by remember{mutableStateOf(level==0)};val count=descendantCount(node,nodes,counts)
    val photos=galleryEvents(node,nodes,events)
    RiboCard(Modifier.padding(start=(level*12).dp)){
        Row(Modifier.fillMaxWidth().clickable{if(children.isNotEmpty())open=!open},verticalAlignment=Alignment.CenterVertically){if(children.isNotEmpty())Icon(if(open)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null)else Icon(Icons.Default.Circle,null,Modifier.size(12.dp));Text(node.name,Modifier.weight(1f).padding(start=8.dp),fontWeight=FontWeight.SemiBold);Text(count.toString(),color=LocalTokens.current.primary,fontWeight=FontWeight.Bold)}
        if(count>0)LinearProgressIndicator({(count.toFloat()/counts.values.sum().coerceAtLeast(1)).coerceIn(0f,1f)},Modifier.fillMaxWidth().padding(top=8.dp),trackColor=LocalTokens.current.surfaceVariant)
        if(photos.isNotEmpty()){LazyRow(Modifier.padding(top=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){itemsIndexed(photos){index,event->AsyncImage(File(event.photoPath!!),"${node.name} photo",Modifier.size(64.dp).clip(LocalTokens.current.cardShape).clickable{onPhoto(photos,index)},contentScale=ContentScale.Crop)}};Text("${photos.size} photo${if(photos.size==1)""else"s"} in this period",style=MaterialTheme.typography.labelSmall,color=LocalTokens.current.mutedText)}
    }
    AnimatedVisibility(open,enter=expandVertically(),exit=shrinkVertically()){Column{children.forEach{StatNode(it,nodes,counts,events,level+1,onPhoto)}}}
}
@Composable private fun PhotoGalleryDialog(photos:List<EventEntity>,index:Int,onIndex:(Int)->Unit,onClose:()->Unit,nodes:List<NodeEntity>){
    val event=photos[index];val name=nodes.find{it.id==event.nodeId}?.name?:"Consumed item"
    AlertDialog(onDismissRequest=onClose,title={Text(name)},text={Column(horizontalAlignment=Alignment.CenterHorizontally){AsyncImage(File(event.photoPath!!),name,Modifier.fillMaxWidth().heightIn(max=420.dp),contentScale=ContentScale.Fit);Text(fullDate(event.timestamp),Modifier.padding(top=8.dp),color=LocalTokens.current.mutedText);Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){IconButton({onIndex((index-1+photos.size)%photos.size)},enabled=photos.size>1){Icon(Icons.Default.ChevronLeft,"Previous photo")};Text("${index+1} / ${photos.size}");IconButton({onIndex((index+1)%photos.size)},enabled=photos.size>1){Icon(Icons.Default.ChevronRight,"Next photo")}}}},confirmButton={TextButton(onClose){Text("Close")}})
}

@Composable private fun SavePhotoScreen(vm:TrackerViewModel,nav:NavHostController){
    val pending by vm.pendingPhoto.collectAsState();val nodes by vm.nodes.collectAsState();val photo=pending
    if(photo==null){Box(Modifier.fillMaxSize(),Alignment.Center){CircularProgressIndicator(color=LocalTokens.current.primary)};return}
    var destinationId by remember(photo.destinationId){mutableStateOf(photo.destinationId)}
    var flavorId by remember(photo.destinationId){mutableStateOf<Long?>(null)}
    var creating by remember{mutableStateOf(false)}
    val destination=nodes.find{it.id==destinationId};val flavors=if(destination==null)emptyList()else nodes.filter{it.id!=destination.id&&it.id in descendantIds(destination,nodes)&&it.isProduct}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LocalTokens.current.horizontal),verticalArrangement=Arrangement.spacedBy(LocalTokens.current.vertical)){
        Row(verticalAlignment=Alignment.CenterVertically){IconButton({vm.discardPendingPhoto();nav.popBackStack()}){Icon(Icons.Default.Close,"Discard photo")};Text("Save photo",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)}
        AsyncImage(File(photo.path),"Photo preview",Modifier.fillMaxWidth().heightIn(max=300.dp).clip(LocalTokens.current.cardShape),contentScale=ContentScale.Fit)
        Row(verticalAlignment=Alignment.CenterVertically){Text("Choose destination",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold);OutlinedButton({creating=true}){Icon(Icons.Default.Add,"Create new");Spacer(Modifier.width(6.dp));Text("Create new")}}
        nodes.sortedBy{pathOf(it,nodes)}.chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{node->FilterChip(destinationId==node.id,{destinationId=node.id;flavorId=null},label={Text(pathOf(node,nodes).let{if(it=="Main category")node.name else "$it / ${node.name}"})},modifier=Modifier.weight(1f))};if(row.size==1)Spacer(Modifier.weight(1f))}}
        Text("Optional flavor",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
        FilterChip(flavorId==null,{flavorId=null},label={Text("No flavor — save to ${destination?.name?:"product"}")})
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){flavors.forEach{node->FilterChip(flavorId==node.id,{flavorId=node.id},label={Text(node.name)})}}
        val finalId=flavorId?:destinationId
        RiboButton(if(flavorId==null)"Save photo"else"Save to ${nodes.find{it.id==flavorId}?.name.orEmpty()}",Modifier.fillMaxWidth(),onClick={finalId?.let{id->vm.savePhoto(id,photo);nav.navigate(Tab.Home.route)}},enabled=finalId!=null)
        Text("Captured ${fullDate(photo.timestamp)}",style=MaterialTheme.typography.labelSmall,color=LocalTokens.current.mutedText,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
    }
    if(creating) CreateDestinationDialog(nodes,{creating=false}){name,parent,product->vm.addNode(name,parent,product){id->destinationId=id;flavorId=null;creating=false}}
}
@Composable private fun CreateDestinationDialog(nodes:List<NodeEntity>,onDismiss:()->Unit,onCreate:(String,Long?,Boolean)->Unit){
    var name by remember{mutableStateOf("")};var product by remember{mutableStateOf(true)};var parentId by remember{mutableStateOf<Long?>(null)}
    AlertDialog(onDismissRequest=onDismiss,title={Text("Create destination")},text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        OutlinedTextField(name,{name=it},singleLine=true,label={Text("Name")})
        Text("Item type",style=MaterialTheme.typography.labelLarge)
        Row{FilterChip(!product,{product=false},label={Text("Category")});Spacer(Modifier.width(8.dp));FilterChip(product,{product=true},label={Text("Product / flavor")})}
        Text("Parent (optional)",style=MaterialTheme.typography.labelLarge)
        FilterChip(parentId==null,{parentId=null},label={Text(if(product)"No parent" else "Main category")})
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){nodes.forEach{node->FilterChip(parentId==node.id,{parentId=node.id},label={Text(node.name)})}}
        Text(if(product)"Choose a product/flavor for this photo, or nest it under a brand or product." else "A category with a parent becomes a subcategory.",style=MaterialTheme.typography.bodySmall,color=LocalTokens.current.mutedText)
    }},confirmButton={Button({onCreate(name,parentId,product)},enabled=name.isNotBlank()){Text("Create")}},dismissButton={TextButton(onDismiss){Text("Cancel")}})
}
@Composable private fun GlobalGalleryScreen(vm:TrackerViewModel){
    val events by vm.events.collectAsState();val nodes by vm.nodes.collectAsState();val photos=events.filter{it.photoPath!=null}.distinctBy{it.photoPath};var viewerIndex by remember{mutableStateOf<Int?>(null)}
    Column(Modifier.fillMaxSize().padding(LocalTokens.current.horizontal)){
        Text("All photos",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("Every captured item, newest first.",color=LocalTokens.current.mutedText)
        Spacer(Modifier.height(LocalTokens.current.vertical))
        if(photos.isEmpty())RiboCard{EmptyState("Your gallery is empty","Take or add a photo, then save it to any category, product, or flavor.")}
        else LazyVerticalGrid(GridCells.Adaptive(120.dp),Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){gridItems(photos){event->Box(Modifier.aspectRatio(1f).clip(LocalTokens.current.cardShape).clickable{viewerIndex=photos.indexOf(event)}){AsyncImage(File(event.photoPath!!),"${nodes.find{it.id==event.nodeId}?.name.orEmpty()} gallery photo",Modifier.fillMaxSize(),contentScale=ContentScale.Crop);Text(shortPhotoDate(event.timestamp),Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha=.65f)).padding(horizontal=6.dp,vertical=3.dp),color=Color.White,style=MaterialTheme.typography.labelSmall)}}}
    }
    viewerIndex?.let{FullscreenPhotoViewer(photos,it,nodes,{viewerIndex=null})}
}

@Composable private fun ProductGalleryScreen(vm:TrackerViewModel,nodeId:Long,nav:NavHostController){
    val nodes by vm.nodes.collectAsState();val events by vm.events.collectAsState();val root=nodes.find{it.id==nodeId}
    var viewerIndex by remember{mutableStateOf<Int?>(null)}
    val photos=if(root==null) emptyList() else galleryEvents(root,nodes,events)
    Column(Modifier.fillMaxSize()){
        Row(Modifier.padding(LocalTokens.current.horizontal),verticalAlignment=Alignment.CenterVertically){IconButton({nav.popBackStack()}){Icon(Icons.Default.ArrowBack,"Back")};Text(root?.name?:"Gallery",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("${photos.size} photos",color=LocalTokens.current.mutedText)}
        if(photos.isEmpty())RiboCard(Modifier.padding(LocalTokens.current.horizontal)){EmptyState("No photos yet","Camera and gallery photos saved to this item or its flavors appear here.")}
        else LazyVerticalGrid(GridCells.Adaptive(minSize=120.dp),Modifier.fillMaxSize(),contentPadding=PaddingValues(LocalTokens.current.horizontal),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){gridItems(photos){event->Box(Modifier.aspectRatio(1f).clip(LocalTokens.current.cardShape).clickable{viewerIndex=photos.indexOf(event)}){AsyncImage(File(event.photoPath!!),"${nodes.find{it.id==event.nodeId}?.name.orEmpty()} gallery photo",Modifier.fillMaxSize(),contentScale=ContentScale.Crop);Text(shortPhotoDate(event.timestamp),Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha=.65f)).padding(horizontal=6.dp,vertical=3.dp),color=Color.White,style=MaterialTheme.typography.labelSmall)}}}
    }
    viewerIndex?.let{index->FullscreenPhotoViewer(photos,index,nodes,{viewerIndex=null})}
}
@Composable private fun FullscreenPhotoViewer(photos:List<EventEntity>,startIndex:Int,nodes:List<NodeEntity>,onClose:()->Unit){
    val pagerState=rememberPagerState(startIndex,pageCount={photos.size})
    Dialog(onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) { Box(Modifier.fillMaxSize().background(Color.Black)){
        HorizontalPager(pagerState,Modifier.fillMaxSize()){page->val event=photos[page];Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally){AsyncImage(File(event.photoPath!!),nodes.find{it.id==event.nodeId}?.name,Modifier.weight(1f).fillMaxWidth(),contentScale=ContentScale.Fit);Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha=.72f)).padding(16.dp)){Text(nodes.find{it.id==event.nodeId}?.name?:"Photo",color=Color.White,fontWeight=FontWeight.SemiBold);Text(fullDate(event.timestamp),color=Color.White.copy(alpha=.75f));Text("${page+1} / ${photos.size}",color=Color.White.copy(alpha=.6f),style=MaterialTheme.typography.labelSmall)}}}
        IconButton(onClose,Modifier.align(Alignment.TopStart).padding(16.dp).statusBarsPadding()){Icon(Icons.Default.Close,"Close gallery",tint=Color.White)}
    } }
}

@Composable private fun HistoryScreen(vm:TrackerViewModel) {
    val nodes by vm.nodes.collectAsState();val events by vm.events.collectAsState();var editing by remember{mutableStateOf<EventEntity?>(null)};var photo by remember{mutableStateOf<String?>(null)}
    LazyColumn(Modifier.fillMaxSize().padding(LocalTokens.current.horizontal),verticalArrangement=Arrangement.spacedBy(LocalTokens.current.vertical)) {
        item{Text("Consumption history",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)}
        if(events.isEmpty()) item{RiboCard{EmptyState("No history yet","Use +1 or take a photo from Home to create your first entry.")}}
        items(events,key={it.id}) { event ->
            val node=nodes.find{it.id==event.nodeId}
            RiboCard {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(node?.name?:"Deleted item", fontWeight=FontWeight.SemiBold)
                        Text(node?.let{ pathOf(it,nodes) }.orEmpty(), style=MaterialTheme.typography.bodySmall)
                        Text(fullDate(event.timestamp))
                        if(event.note.isNotBlank()) Text(event.note, style=MaterialTheme.typography.bodySmall)
                    }
                    if(event.photoPath!=null) AsyncImage(File(event.photoPath), null, Modifier.size(62.dp).clip(LocalTokens.current.cardShape).clickable{ photo=event.photoPath }, contentScale=ContentScale.Crop)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.End) {
                    TextButton({ editing=event }) { Text("Edit date / note") }
                    TextButton({ vm.deleteEvent(event) }) { Text("Delete", color=MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
    editing?.let{EventEditDialog(it,nodes,{editing=null}){nodeId,ts,note->vm.editEvent(it.id,nodeId,ts,note);editing=null}}
    photo?.let{AlertDialog(onDismissRequest={photo=null},confirmButton={TextButton({photo=null}){Text("Close")}},title={Text("Attached photo")},text={AsyncImage(File(it),null,Modifier.fillMaxWidth().heightIn(max=420.dp),contentScale=ContentScale.Fit)})}
}
@Composable private fun EventEditDialog(event:EventEntity,nodes:List<NodeEntity>,onDismiss:()->Unit,onSave:(Long,Long,String)->Unit) {
    var timestamp by remember { mutableLongStateOf(event.timestamp) }
    var note by remember { mutableStateOf(event.note) }
    var nodeId by remember { mutableLongStateOf(event.nodeId) }
    val context=LocalContext.current
    AlertDialog(
        onDismissRequest=onDismiss,
        title={ Text("Edit entry") },
        text={ Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ pickDateTime(context,timestamp){ timestamp=it } }) { Icon(Icons.Default.CalendarMonth,null); Spacer(Modifier.width(8.dp)); Text(fullDate(timestamp)) }
            Text("Assigned item",style=MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){nodes.forEach{node->FilterChip(nodeId==node.id,{nodeId=node.id},label={Text(node.name)})}}
            OutlinedTextField(note,{ note=it },label={ Text("Note (optional)") })
        } },
        confirmButton={ Button({ onSave(nodeId,timestamp,note) },enabled=nodes.any{it.id==nodeId}) { Text("Save") } },
        dismissButton={ TextButton(onDismiss) { Text("Cancel") } }
    )
}

@Composable private fun AppearanceScreen(vm:TrackerViewModel) {
    val saved by vm.appearance.collectAsState(); var draft by remember(saved){mutableStateOf(saved)}
    val cameraSaved by vm.cameraPrefs.collectAsState(); var cameraDraft by remember(cameraSaved){mutableStateOf(cameraSaved)}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LocalTokens.current.horizontal),verticalArrangement=Arrangement.spacedBy(LocalTokens.current.vertical)) {
        Text("Appearance",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
        Text("Changes in the preview are instant. Apply to update the whole app.",color=MaterialTheme.colorScheme.onSurfaceVariant)
        RiboTheme(draft){RiboCard(gradientTarget=1){
            Text("LIVE PREVIEW",style=MaterialTheme.typography.labelLarge,color=LocalTokens.current.primary);Spacer(Modifier.height(8.dp))
            Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Energy Drinks  →  Red Bull  →  Peach");Text("Weekly consumption",style=MaterialTheme.typography.bodySmall)};Text("8",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)}
            Spacer(Modifier.height(10.dp));Row(Modifier.height(64.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(58.dp).clip(LocalTokens.current.cardShape).background(LocalTokens.current.secondary),contentAlignment=Alignment.Center){Icon(Icons.Default.Image,null)};Column(Modifier.weight(1f).padding(start=10.dp)){Text("Peach Red Bull");Text("Product card",style=MaterialTheme.typography.bodySmall)};RiboButton("+1",onClick={})}
            NavigationBar(Modifier.padding(top=12.dp).clip(LocalTokens.current.navShape),containerColor=LocalTokens.current.surface.copy(alpha=.8f)){listOf(Icons.Default.Home to "Home",Icons.Default.AccountTree to "Tree",Icons.Default.BarChart to "Stats",Icons.Default.History to "History").forEachIndexed{i,(icon,label)->NavigationBarItem(i==0,{},icon={Icon(icon,label)},label={Text(label)})}}
        }}
        Text("Preset themes",style=MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { presets.forEach{(name,_)->FilterChip(draft.preset==name,{val p=presetFor(name,draft.dark);draft=p.copy(radius=draft.radius,buttonRadius=draft.buttonRadius,inputRadius=draft.inputRadius,dialogRadius=draft.dialogRadius,navRadius=draft.navRadius,density=draft.density,border=draft.border,borderWidth=draft.borderWidth,elevation=draft.elevation)},label={Text(name)})} }
        Row(verticalAlignment=Alignment.CenterVertically){Text("Dark variant",Modifier.weight(1f));Switch(draft.dark,{dark->if(presets.containsKey(draft.preset)){val variant=presetFor(draft.preset,dark);draft=variant.copy(radius=draft.radius,buttonRadius=draft.buttonRadius,inputRadius=draft.inputRadius,dialogRadius=draft.dialogRadius,navRadius=draft.navRadius,density=draft.density,border=draft.border,borderWidth=draft.borderWidth,elevation=draft.elevation)}else draft=draft.copy(dark=dark)})}
        RiboCard { Text("Colors",fontWeight=FontWeight.SemiBold);ColorSlider("Background",draft.background){draft=draft.copy(background=it)};ColorSlider("Cards",draft.surface){draft=draft.copy(surface=it)};ColorSlider("Primary",draft.primary){draft=draft.copy(primary=it)};ColorSlider("Secondary",draft.secondary){draft=draft.copy(secondary=it)};ColorSlider("Text",draft.text){draft=draft.copy(text=it)} }
        RiboCard { Row(verticalAlignment=Alignment.CenterVertically){Text("Gradients",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Switch(draft.gradient,{draft=draft.copy(gradient=it)})}
            Text("Direction");FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Horizontal","Vertical","Diagonal").forEachIndexed{i,v->FilterChip(draft.direction==i,{draft=draft.copy(direction=i)},label={Text(v)})}}
            SliderLabel("Intensity",draft.intensity,{draft=draft.copy(intensity=it)},0f,1f)
            Text("Apply gradients to"); listOf(1 to "Background",2 to "Cards",4 to "Buttons & headers").forEach{(bit,label)->Row(verticalAlignment=Alignment.CenterVertically){Checkbox(draft.gradientTargets and bit!=0,{checked->draft=draft.copy(gradientTargets=if(checked)draft.gradientTargets or bit else draft.gradientTargets and bit.inv())});Text(label)}}
        }
        RiboCard {
            Text("Corner rounding",fontWeight=FontWeight.SemiBold)
            FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Sharp" to 0f,"Slight" to 6f,"Rounded" to 18f,"Extra" to 28f,"Pill" to 50f).forEach { (name,value) -> FilterChip(draft.radius==value,{ draft=draft.copy(radius=value,buttonRadius=value,inputRadius=value,dialogRadius=value,navRadius=value) },label={ Text(name) }) } }
            SliderLabel("Cards",draft.radius,{ draft=draft.copy(radius=it) },0f,50f)
            SliderLabel("Buttons",draft.buttonRadius,{ draft=draft.copy(buttonRadius=it) },0f,50f)
            SliderLabel("Inputs",draft.inputRadius,{ draft=draft.copy(inputRadius=it) },0f,50f)
            SliderLabel("Dialogs",draft.dialogRadius,{ draft=draft.copy(dialogRadius=it) },0f,50f)
            SliderLabel("Navigation",draft.navRadius,{ draft=draft.copy(navRadius=it) },0f,50f)
        }
        RiboCard { Text("Spacing & surfaces",fontWeight=FontWeight.SemiBold);SliderLabel("Density",draft.density,{draft=draft.copy(density=it)},.75f,1.4f);Row(verticalAlignment=Alignment.CenterVertically){Text("Borders",Modifier.weight(1f));Switch(draft.border,{draft=draft.copy(border=it)})};SliderLabel("Border thickness",draft.borderWidth,{draft=draft.copy(borderWidth=it)},.5f,4f);SliderLabel("Card elevation",draft.elevation,{draft=draft.copy(elevation=it)},0f,12f) }
        RiboCard {
            Text("Camera",fontWeight=FontWeight.SemiBold)
            Row { listOf("Solo","Duo").forEach { mode -> FilterChip(cameraDraft.mode==mode,{cameraDraft=cameraDraft.copy(mode=mode)},label={Text(mode)}) ; Spacer(Modifier.width(8.dp)) } }
            Row(verticalAlignment=Alignment.CenterVertically) { Text("Optional countdown",Modifier.weight(1f)); Switch(cameraDraft.countdownEnabled,{cameraDraft=cameraDraft.copy(countdownEnabled=it)}) }
            if(cameraDraft.countdownEnabled) Row { listOf(3,5,10).forEach{s->FilterChip(cameraDraft.countdownSeconds==s,{cameraDraft=cameraDraft.copy(countdownSeconds=s)},label={Text("${s}s")});Spacer(Modifier.width(8.dp))} }
            Text("Normal mode is used by default. Timer and Solo/Duo are independent settings.",style=MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedButton({draft=AppearancePrefs();cameraDraft=CameraPrefs()},Modifier.weight(1f)){Text("Reset")};RiboButton("Apply",Modifier.weight(1f),{vm.saveAppearance(draft);vm.saveCameraPrefs(cameraDraft)}) }
        Spacer(Modifier.height(32.dp))
    }
}
@Composable private fun ColorSlider(name:String,value:Int,onChange:(Int)->Unit) { var c by remember(value){mutableStateOf(Color(value))};Text(name,style=MaterialTheme.typography.bodySmall);Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(28.dp).clip(LocalTokens.current.cardShape).background(c));Column(Modifier.weight(1f).padding(start=8.dp)){ColorChannel("R",c.red){c=c.copy(red=it);onChange(c.toIntArgb())};ColorChannel("G",c.green){c=c.copy(green=it);onChange(c.toIntArgb())};ColorChannel("B",c.blue){c=c.copy(blue=it);onChange(c.toIntArgb())}}} }
@Composable private fun ColorChannel(label:String,value:Float,onChange:(Float)->Unit){Row(verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.width(20.dp),style=MaterialTheme.typography.labelSmall);Slider(value,onChange,Modifier.weight(1f),valueRange=0f..1f)} }
private fun Color.toIntArgb():Int=(alpha.toIntFloat(255) shl 24) or (red.toIntFloat(255) shl 16) or (green.toIntFloat(255) shl 8) or blue.toIntFloat(255)
private fun Float.toIntFloat(scale:Int)=(this*scale).toInt().coerceIn(0,scale)
@Composable private fun SliderLabel(label:String,value:Float,onChange:(Float)->Unit,min:Float,max:Float){Row(verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.width(112.dp),style=MaterialTheme.typography.bodySmall);Slider(value,onChange,Modifier.weight(1f),valueRange=min..max);Text(String.format(Locale.getDefault(),"%.1f",value),Modifier.width(42.dp),textAlign=TextAlign.End)}}

private fun pathOf(node:NodeEntity,nodes:List<NodeEntity>):String { val parts=mutableListOf(node.name);var parent=node.parentId;while(parent!=null){val next=nodes.find{it.id==parent}?:break;parts+=next.name;parent=next.parentId};return parts.drop(1).reversed().joinToString(" / ").ifEmpty{"Main category"} }
private fun summaryText(products:List<NodeEntity>,counts:Map<Long,Int>,period:String):String {val top=products.sortedByDescending{counts[it.id]?:0}.take(3).filter{(counts[it.id]?:0)>0};return if(top.isEmpty())"No consumption in this $period." else "This $period: "+top.joinToString("; "){"${it.name} ${counts[it.id]}"}.plus(". " + (top.maxByOrNull{counts[it.id]?:0}?.let{"${it.name} was your most consumed item."}?:""))}
private fun shortDate(ts:Long)=SimpleDateFormat("MMM d, HH:mm",Locale.getDefault()).format(ts)
private fun shortPhotoDate(ts:Long)=SimpleDateFormat("MMM d · HH:mm",Locale.getDefault()).format(ts)
private fun fullDate(ts:Long)=SimpleDateFormat("EEE, MMM d yyyy · HH:mm",Locale.getDefault()).format(ts)
private fun newPhoto(context:Context):File=File(context.filesDir,"photos").apply{mkdirs()}.let{File(it,"${System.currentTimeMillis()}.jpg")}
private fun copyIntoPrivate(context:Context,uri:Uri):String?=runCatching{val out=newPhoto(context);context.contentResolver.openInputStream(uri)?.use{input->out.outputStream().use{input.copyTo(it)}};out.absolutePath}.getOrNull()
private fun pickDateTime(context:Context,initial:Long,result:(Long)->Unit){val cal=Calendar.getInstance().apply{timeInMillis=initial};DatePickerDialog(context,{_,y,m,d->cal.set(y,m,d);TimePickerDialog(context,{_,h,min->cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,min);result(cal.timeInMillis)},cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show()},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()}
