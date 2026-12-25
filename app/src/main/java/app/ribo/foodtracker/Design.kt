package app.ribo.foodtracker

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val presets = listOf(
    "Midnight" to AppearancePrefs(preset="Midnight", dark=true, background=0xFF08090C.toInt(), surface=0xFF171A21.toInt(), primary=0xFF9CA8FF.toInt(), secondary=0xFF4CC9A7.toInt(), text=0xFFF5F5F5.toInt(), gradient=true, direction=2, intensity=.25f, gradientTargets=7),
    "Ocean" to AppearancePrefs(preset="Ocean", dark=true, background=0xFF06151E.toInt(), surface=0xFF0D2C3B.toInt(), primary=0xFF20C5E8.toInt(), secondary=0xFF2FE3B6.toInt(), text=0xFFEAFBFF.toInt(), gradient=true, direction=0, intensity=.28f, gradientTargets=7),
    "Sunset" to AppearancePrefs(preset="Sunset", background=0xFFFFF4EC.toInt(), surface=0xFFFFFAF7.toInt(), primary=0xFFEB6A4C.toInt(), secondary=0xFFB14AA6.toInt(), text=0xFF351F2B.toInt(), gradient=true, direction=2, intensity=.24f),
    "Aurora" to AppearancePrefs(preset="Aurora", dark=true, background=0xFF071B1A.toInt(), surface=0xFF10302D.toInt(), primary=0xFF36D49A.toInt(), secondary=0xFF3DA5E8.toInt(), text=0xFFEEFFF9.toInt(), gradient=true, direction=0, intensity=.25f, gradientTargets=7),
    "Cherry" to AppearancePrefs(preset="Cherry", background=0xFFFFF2F5.toInt(), surface=0xFFFFFBFC.toInt(), primary=0xFFDC2857.toInt(), secondary=0xFFF06D9D.toInt(), text=0xFF3D1720.toInt(), gradient=true, direction=2, intensity=.22f),
    "Lavender" to AppearancePrefs(preset="Lavender", background=0xFFF7F5FB.toInt(), surface=0xFFFFFFFF.toInt(), primary=0xFF7251B5.toInt(), secondary=0xFFB25C9B.toInt(), text=0xFF25212B.toInt()),
    "Minimal" to AppearancePrefs(preset="Minimal", background=0xFFF3F4F6.toInt(), surface=0xFFFFFFFF.toInt(), primary=0xFF30343B.toInt(), secondary=0xFF757B85.toInt(), text=0xFF17191D.toInt())
).toMap()

private fun contrastOn(color: Color) = if (color.luminance() > .42f) Color(0xFF101114) else Color(0xFFFFFFFF)
fun presetFor(name: String, dark: Boolean): AppearancePrefs {
    val base = presets[name] ?: presets.getValue("Midnight")
    if (dark == base.dark) return base.copy(dark=dark)
    return if (dark) base.copy(
        dark=true,
        background=if(base.preset=="Minimal") 0xFF0F1114.toInt() else base.primary.copyToColor().darken(.84f).toArgbInt(),
        surface=if(base.preset=="Minimal") 0xFF1A1C20.toInt() else base.primary.copyToColor().darken(.68f).toArgbInt(),
        primary=base.primary.copyToColor().lighten(.2f).toArgbInt(),
        secondary=base.secondary.copyToColor().lighten(.15f).toArgbInt(),
        text=0xFFF6F4F8.toInt()
    ) else base.copy(
        dark=false,
        background=if(base.preset=="Minimal") 0xFFF3F4F6.toInt() else base.primary.copyToColor().lighten(.82f).toArgbInt(),
        surface=0xFFFFFFFF.toInt(),
        primary=base.primary.copyToColor().darken(.15f).toArgbInt(),
        secondary=base.secondary.copyToColor().darken(.1f).toArgbInt(),
        text=0xFF211F24.toInt()
    )
}
private fun Int.copyToColor()=Color(this)
private fun Color.darken(amount:Float)=Color(red*(1f-amount),green*(1f-amount),blue*(1f-amount),alpha)
private fun Color.lighten(amount:Float)=Color(red+(1f-red)*amount,green+(1f-green)*amount,blue+(1f-blue)*amount,alpha)
private fun Color.toArgbInt()=((alpha*255).toInt().coerceIn(0,255) shl 24) or ((red*255).toInt().coerceIn(0,255) shl 16) or ((green*255).toInt().coerceIn(0,255) shl 8) or (blue*255).toInt().coerceIn(0,255)

data class Tokens(
    val prefs: AppearancePrefs,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val secondary: Color,
    val text: Color,
    val mutedText: Color,
    val onPrimary: Color,
    val onSecondary: Color,
    val outline: Color,
    val cardShape: RoundedCornerShape,
    val buttonShape: RoundedCornerShape,
    val navShape: RoundedCornerShape,
    val horizontal: Dp,
    val vertical: Dp
)
val LocalTokens = staticCompositionLocalOf {
    val p=presets.getValue("Midnight")
    Tokens(p,Color(p.background),Color(p.surface),Color(p.surface),Color(p.primary),Color(p.secondary),Color(p.text),Color(p.text),Color.Black,Color.Black,Color.White,RoundedCornerShape(18.dp),RoundedCornerShape(18.dp),RoundedCornerShape(28.dp),16.dp,12.dp)
}

@Composable
fun RiboTheme(prefs: AppearancePrefs, content: @Composable () -> Unit) {
    val background=Color(prefs.background);val surface=Color(prefs.surface)
    val primary=Color(prefs.primary);val secondary=Color(prefs.secondary);val text=Color(prefs.text)
    val surfaceVariant=surface.mix(if(prefs.dark)Color.White else Color.Black,.055f)
    val onPrimary=contrastOn(primary);val onSecondary=contrastOn(secondary)
    val tokens=Tokens(prefs,background,surface,surfaceVariant,primary,secondary,text,text.copy(alpha=.68f),onPrimary,onSecondary,primary.copy(alpha=.32f),RoundedCornerShape(prefs.radius.dp),RoundedCornerShape(prefs.buttonRadius.dp),RoundedCornerShape(prefs.navRadius.dp),(16*prefs.density).dp,(12*prefs.density).dp)
    val scheme=if(prefs.dark) darkColorScheme(primary=primary,onPrimary=onPrimary,primaryContainer=primary.copy(alpha=.22f).compositeOver(surface),onPrimaryContainer=text,secondary=secondary,onSecondary=onSecondary,secondaryContainer=secondary.copy(alpha=.2f).compositeOver(surface),onSecondaryContainer=text,tertiary=secondary,onTertiary=onSecondary,background=background,onBackground=text,surface=surface,onSurface=text,surfaceVariant=surfaceVariant,onSurfaceVariant=tokens.mutedText,outline=tokens.outline,outlineVariant=tokens.outline.copy(alpha=.2f),error=Color(0xFFFF7B7B),onError=Color.Black)
        else lightColorScheme(primary=primary,onPrimary=onPrimary,primaryContainer=primary.copy(alpha=.12f).compositeOver(surface),onPrimaryContainer=text,secondary=secondary,onSecondary=onSecondary,secondaryContainer=secondary.copy(alpha=.12f).compositeOver(surface),onSecondaryContainer=text,tertiary=secondary,onTertiary=onSecondary,background=background,onBackground=text,surface=surface,onSurface=text,surfaceVariant=surfaceVariant,onSurfaceVariant=tokens.mutedText,outline=tokens.outline,outlineVariant=tokens.outline.copy(alpha=.2f),error=Color(0xFFBA1A1A),onError=Color.White)
    val shapes=Shapes(extraSmall=RoundedCornerShape(prefs.inputRadius.dp),small=RoundedCornerShape(prefs.inputRadius.dp),medium=tokens.cardShape,large=RoundedCornerShape(prefs.dialogRadius.dp),extraLarge=RoundedCornerShape(prefs.dialogRadius.dp))
    CompositionLocalProvider(LocalTokens provides tokens) { MaterialTheme(colorScheme=scheme,typography=Typography(),shapes=shapes,content=content) }
}
private fun Color.mix(other:Color,amount:Float)=Color(red*(1-amount)+other.red*amount,green*(1-amount)+other.green*amount,blue*(1-amount)+other.blue*amount,alpha)
private fun Color.compositeOver(background:Color)=Color(red*alpha+background.red*(1-alpha),green*alpha+background.green*(1-alpha),blue*alpha+background.blue*(1-alpha),1f)
@Composable fun riboBrush(target:Int=1):Brush {
    val t=LocalTokens.current
    val solid=when(target){1->t.background;2->t.surface;4->t.primary;else->t.surfaceVariant}
    val amount=(.12f+t.prefs.intensity*.38f).coerceIn(.1f,.5f)
    val colors=when(target){4->listOf(t.primary,t.secondary.mix(t.primary,.25f));1->listOf(t.background.mix(t.primary,amount),t.background.mix(t.secondary,amount),t.background);else->listOf(t.surface.mix(t.primary,amount),t.surface.mix(t.secondary,amount*.7f),t.surface)}
    return if(t.prefs.gradient&&t.prefs.gradientTargets and target!=0) when(t.prefs.direction){1->Brush.verticalGradient(colors);2->Brush.linearGradient(colors);else->Brush.horizontalGradient(colors)} else Brush.linearGradient(listOf(solid,solid))
}
@Composable fun RiboCard(modifier:Modifier=Modifier,gradientTarget:Int=2,content:@Composable ColumnScope.()->Unit){
    val t=LocalTokens.current;val border=if(t.prefs.border)BorderStroke(t.prefs.borderWidth.dp,t.outline)else null
    Card(modifier.fillMaxWidth().shadow(if(t.prefs.elevation==0f)0.dp else t.prefs.elevation.dp,t.cardShape,clip=false),shape=t.cardShape,border=border,colors=CardDefaults.cardColors(containerColor=Color.Transparent,contentColor=t.text),elevation=CardDefaults.cardElevation(0.dp)){Column(Modifier.background(riboBrush(gradientTarget)).padding(horizontal=t.horizontal,vertical=t.vertical),content=content)}
}
@Composable fun RiboButton(text:String,modifier:Modifier=Modifier,onClick:()->Unit,primary:Boolean=true,enabled:Boolean=true){
    val t=LocalTokens.current;val gradient=t.prefs.gradient&&t.prefs.gradientTargets and 4!=0
    Button(onClick,modifier.background(if(gradient)riboBrush(4) else Brush.linearGradient(listOf(if(primary)t.primary else t.secondary,if(primary)t.primary else t.secondary)),t.buttonShape).clip(t.buttonShape),enabled=enabled,shape=t.buttonShape,colors=ButtonDefaults.buttonColors(containerColor=Color.Transparent,contentColor=if(primary)t.onPrimary else t.onSecondary,disabledContainerColor=t.surfaceVariant,disabledContentColor=t.mutedText)){Text(text)}
}
@Composable fun RiboIconButton(text:String,onClick:()->Unit){val t=LocalTokens.current;FilledTonalButton(onClick,shape=t.buttonShape,colors=ButtonDefaults.filledTonalButtonColors(containerColor=t.primary.copy(alpha=.16f),contentColor=t.primary),contentPadding=PaddingValues(horizontal=14.dp)){Text(text)}}
