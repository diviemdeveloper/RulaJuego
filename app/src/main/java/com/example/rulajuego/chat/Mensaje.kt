package com.example.rulajuego.chat

const val YO = 0
const val DUENO = 1
const val SISTEMA = 2

data class Mensaje(val remitente: Int, val texto: String, val hora: String)

data class ChatJuego(
    val id: Int,
    val titulo: String,
    val plataforma: String,
    val modalidad: String,
    val propietario: String,
    var reservadoPor: String? = null
)
