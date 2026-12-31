
package com.wearstudent.phone
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
val Rain900=Color(0xFF394931); val Rain700=Color(0xFF546A50); val Rain500=Color(0xFF7E8A6D)
val Rain300=Color(0xFF9EB891); val Rain200=Color(0xFFADB6AB); val Rain100=Color(0xFFABB6A9)
val Ink=Color(0xFF16210F); val InkSoft=Color(0xFF546A50); val Paper=Color(0xFFF4F7EF)
val GlassWhite=Color.White.copy(alpha=0.62f); val GlassBorder=Color.White.copy(alpha=0.85f)
@Composable fun WearStudentTheme(content:@Composable ()->Unit){
  MaterialTheme(colorScheme=lightColorScheme(primary=Rain700,secondary=Rain500,background=Paper,surface=Color.White,onBackground=Ink,onSurface=Ink),content=content)}
@Composable fun SfondoApp(content:@Composable BoxScope.()->Unit){
  Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFEAF2E2),Color(0xFFF7FAF2),Color(0xFFDCE8D2)))) ){
    Box(Modifier.size(340.dp).align(Alignment.TopEnd).offset(x=110.dp,y=(-90).dp).clip(RoundedCornerShape(50)).background(Rain300.copy(alpha=0.35f)))
    Box(Modifier.size(300.dp).align(Alignment.BottomStart).offset(x=(-120).dp,y=110.dp).clip(RoundedCornerShape(50)).background(Rain200.copy(alpha=0.40f)))
    content()}}
@Composable fun Titolo(t:String){Text(t,color=Ink,fontSize=34.sp,fontWeight=FontWeight.ExtraBold,lineHeight=38.sp)}
@Composable fun Sottotitolo(t:String){Text(t,color=InkSoft,fontSize=15.sp,lineHeight=20.sp)}
@Composable fun GlassCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){
  Column(modifier.shadow(10.dp,RoundedCornerShape(28.dp),clip=false).clip(RoundedCornerShape(28.dp)).background(GlassWhite).border(1.dp,GlassBorder,RoundedCornerShape(28.dp)).padding(18.dp),content=content)}
@Composable fun GlassButton(testo:String,modifier:Modifier=Modifier,primario:Boolean=false,onClick:()->Unit){
  Box(modifier.shadow(6.dp,RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(if(primario)Rain700 else GlassWhite).border(1.dp,GlassBorder,RoundedCornerShape(50)).clickable{onClick()}.padding(horizontal=18.dp,vertical=13.dp),contentAlignment=Alignment.Center){
    Text(testo,color=if(primario)Color.White else Rain900,fontWeight=FontWeight.Bold,fontSize=15.sp)}}
