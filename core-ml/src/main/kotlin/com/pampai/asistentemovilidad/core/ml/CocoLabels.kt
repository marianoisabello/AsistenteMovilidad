package com.pampai.asistentemovilidad.core.ml

/**
 * Las 80 clases de COCO en el mismo orden que usa el head de YOLO26-N,
 * traducidas al español: el modelo devuelve el índice de clase, no el
 * nombre, y `SystemTtsAnnouncer` habla en español — antes de esto la app
 * anunciaba el nombre en inglés del COCO original con voz en español.
 */
internal object CocoLabels {
    private val NAMES_ES = listOf(
        "persona", "bicicleta", "auto", "moto", "avión", "colectivo", "tren", "camión", "bote",
        "semáforo", "hidrante", "cartel de pare", "parquímetro", "banco", "pájaro", "gato",
        "perro", "caballo", "oveja", "vaca", "elefante", "oso", "cebra", "jirafa", "mochila",
        "paraguas", "cartera", "corbata", "valija", "frisbee", "esquís", "snowboard", "pelota",
        "barrilete", "bate de béisbol", "guante de béisbol", "patineta", "tabla de surf",
        "raqueta de tenis", "botella", "copa", "taza", "tenedor", "cuchillo", "cuchara", "bol",
        "banana", "manzana", "sándwich", "naranja", "brócoli", "zanahoria", "pancho", "pizza",
        "dona", "torta", "silla", "sillón", "maceta", "cama", "mesa", "inodoro", "televisor",
        "notebook", "mouse", "control remoto", "teclado", "celular", "microondas", "horno",
        "tostadora", "pileta", "heladera", "libro", "reloj", "florero", "tijera",
        "oso de peluche", "secador de pelo", "cepillo de dientes",
    )

    fun nameFor(classId: Int): String = NAMES_ES.getOrElse(classId) { "obstáculo" }
}
