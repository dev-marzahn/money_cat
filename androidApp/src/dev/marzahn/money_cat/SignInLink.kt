package dev.marzahn.money_cat

import android.content.Context

fun Context.signInLink(): String = "moneycat://$packageName"
