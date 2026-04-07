package com.example.myapplicationgiuaky

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.io.ByteArrayOutputStream

class MainActivity : ComponentActivity() {
    private lateinit var databaseReference: DatabaseReference
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
        databaseReference = FirebaseDatabase.getInstance().getReference("Products")

        setContent {
            MainScreen(
                databaseReference = databaseReference,
                onLogout = {
                    auth.signOut()
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                }
            )
        }
    }
}

@Composable
fun MainScreen(databaseReference: DatabaseReference, onLogout: () -> Unit) {
    var productList by remember { mutableStateOf(listOf<Product>()) }
    var tenSp by remember { mutableStateOf("") }
    var loaiSp by remember { mutableStateOf("") }
    var gia by remember { mutableStateOf("") }
    var imageBase64 by remember { mutableStateOf<String?>(null) }
    var currentEditId by remember { mutableStateOf<String?>(null) }
    
    val context = LocalContext.current

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            imageBase64 = encodeImageToBase64(context, it)
        }
    }

    LaunchedEffect(Unit) {
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Product>()
                for (data in snapshot.children) {
                    data.getValue(Product::class.java)?.let { list.add(it) }
                }
                productList = list
            }
            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(context, "Lỗi: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Quản lý sản phẩm", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Button(onClick = onLogout) { Text("Đăng xuất") }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Form
        OutlinedTextField(value = tenSp, onValueChange = { tenSp = it }, label = { Text("Tên sản phẩm") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = loaiSp, onValueChange = { loaiSp = it }, label = { Text("Loại sản phẩm") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = gia, 
            onValueChange = { gia = it }, 
            label = { Text("Giá") }, 
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )

        Spacer(modifier = Modifier.height(8.dp))
        
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { pickImageLauncher.launch("image/*") }) {
                Text(if (imageBase64 == null) "Chọn ảnh" else "Đã chọn ảnh")
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (imageBase64 != null) {
                val bitmap = decodeBase64(imageBase64!!)
                bitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(50.dp),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                if (tenSp.isEmpty() || loaiSp.isEmpty() || gia.isEmpty() || (imageBase64 == null && currentEditId == null)) {
                    Toast.makeText(context, "Vui lòng nhập đủ thông tin", Toast.LENGTH_SHORT).show()
                    return@Button
                }
                val id = currentEditId ?: databaseReference.push().key ?: ""
                val product = Product(id, tenSp, loaiSp, gia.toDouble(), imageBase64 ?: "")
                databaseReference.child(id).setValue(product).addOnCompleteListener {
                    if (it.isSuccessful) {
                        Toast.makeText(context, "Lưu thành công", Toast.LENGTH_SHORT).show()
                        tenSp = ""; loaiSp = ""; gia = ""; imageBase64 = null; currentEditId = null
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (currentEditId == null) "THÊM SẢN PHẨM" else "CẬP NHẬT")
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn {
            items(productList) { product ->
                ProductItem(
                    product = product,
                    onEdit = {
                        tenSp = it.tenSp
                        loaiSp = it.loaiSp
                        gia = it.gia.toString()
                        imageBase64 = it.imageUrl
                        currentEditId = it.id
                    },
                    onDelete = {
                        databaseReference.child(it.id).removeValue()
                    }
                )
            }
        }
    }
}

@Composable
fun ProductItem(product: Product, onEdit: (Product) -> Unit, onDelete: (Product) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val bitmap = decodeBase64(product.imageUrl)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(60.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = product.tenSp, fontWeight = FontWeight.Bold)
                Text(text = "Loại: ${product.loaiSp}")
                Text(text = "Giá: ${product.gia}")
            }
            IconButton(onClick = { onEdit(product) }) {
                Icon(Icons.Default.Edit, contentDescription = "Sửa")
            }
            IconButton(onClick = { onDelete(product) }) {
                Icon(Icons.Default.Delete, contentDescription = "Xóa")
            }
        }
    }
}

fun encodeImageToBase64(context: android.content.Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val selectedImage = BitmapFactory.decodeStream(inputStream)
        val newWidth = 300
        val newHeight = (selectedImage.height * (300.0 / selectedImage.width)).toInt()
        val resizedBitmap = Bitmap.createScaledBitmap(selectedImage, newWidth, newHeight, true)
        val baos = ByteArrayOutputStream()
        resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 60, baos)
        Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT)
    } catch (e: Exception) {
        null
    }
}

fun decodeBase64(base64Str: String): Bitmap? {
    return try {
        val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
    } catch (e: Exception) {
        null
    }
}
