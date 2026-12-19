package io.github.u0axuan.goofishlite.data.model

import java.time.LocalDate

data class Sale(val date:LocalDate,val model:String,val cents:Long)
object Receipts {
    fun parse(raw:String):List<Sale> {
        require(raw.length <= 100000)
        val rows = raw.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.map {
            val fields = it.split(',', '，').map(String::trim)
            require(fields.size == 3 && fields[1].length in 1..100)
            val date = LocalDate.parse(fields[0])
            require(!date.isAfter(LocalDate.now()))
            val amount = fields[2].removePrefix("¥").removePrefix("￥")
            require(Regex("[0-9]{1,9}([.][0-9]{1,2})?").matches(amount))
            Sale(date,fields[1],requireNotNull(listingCents(amount)))
        }.toList()
        require(rows.size in 1..1000)
        return rows
    }
    fun median(rows:List<Sale>):String {
        val all = rows.map { it.cents }.sorted()
        require(all.isNotEmpty())
        return formatCents((all[(all.size-1)/2]+all[all.size/2]+1)/2)
    }
}
