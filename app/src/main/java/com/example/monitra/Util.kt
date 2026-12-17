package com.example.monitra

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import java.text.NumberFormat
import java.util.Locale

fun rp(n: Int) = "Rp " + NumberFormat.getInstance(Locale("id", "ID")).format(n)

fun rp(n: Long) = "Rp " + NumberFormat.getInstance(Locale("id", "ID")).format(n)

fun TextView.badge(teks: String, bg: Int, warna: Int, icon: Int?) {
    text = teks
    setBackgroundResource(bg)
    val c = ContextCompat.getColor(context, warna)
    setTextColor(c)
    setCompoundDrawablesWithIntrinsicBounds(icon ?: 0, 0, 0, 0)
    TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(c))
}