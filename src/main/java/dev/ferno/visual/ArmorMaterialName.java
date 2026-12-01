package dev.ferno.visual;

/** По названию предмета брони узнаёт, из какого она материала. Без кода Майнкрафта */
final class ArmorMaterialName {
    static String of(String item) {
        for (String material : new String[]{"netherite", "diamond", "iron", "chainmail", "leather", "copper"}) {
            if (item.startsWith(material + "_")) return material;
        }
        if (item.startsWith("golden_")) return "gold";
        if (item.startsWith("turtle_")) return "turtle_scute";
        // незнакомый предмет: рисунок алмазной брони, он самый светлый и ровный
        return "diamond";
    }
}
