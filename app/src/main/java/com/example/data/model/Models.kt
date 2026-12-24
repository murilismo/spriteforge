package com.example.data.model

import androidx.compose.runtime.Immutable

enum class AssetType(val storageValue: String, val labelPt: String) {
    CHARACTER_SPRITE("CHARACTER_SPRITE", "Sprite / Personagem"),
    BACKGROUND_PARALLAX("BACKGROUND_PARALLAX", "Cenário / Parallax");

    companion object {
        fun fromStorage(value: String): AssetType =
            entries.firstOrNull { it.storageValue == value } ?: CHARACTER_SPRITE
    }
}

enum class ParallaxLayer(
    val storageValue: String,
    val labelPt: String,
    val promptHint: String
) {
    FULL_SCENE(
        "FULL_SCENE",
        "Cena completa",
        "complete layered 2D side-scrolling game background scene with clear atmospheric depth"
    ),
    SKY_FAR(
        "SKY_FAR",
        "Céu / Fundo",
        "distant sky and far horizon parallax background layer, minimal foreground clutter, wide atmospheric gradient"
    ),
    MIDGROUND(
        "MIDGROUND",
        "Meio-termo",
        "midground parallax environment layer with distant silhouettes and repeating horizontal composition"
    ),
    FOREGROUND(
        "FOREGROUND",
        "Primeiro plano",
        "foreground framing silhouette parallax layer with open center space for gameplay"
    );

    companion object {
        fun fromStorage(value: String?): ParallaxLayer =
            entries.firstOrNull { it.storageValue == value } ?: FULL_SCENE
    }
}

enum class BgRemovalMode(val storageValue: String, val labelPt: String, val helperText: String) {
    SMART_EDGE(
        "SMART_EDGE",
        "Bordas",
        "Remove a cor a partir dos 4 cantos, preservando detalhes internos iguais."
    ),
    GLOBAL_CHROMA(
        "GLOBAL_CHROMA",
        "Cor global",
        "Remove a cor em toda a imagem (ótimo para vãos entre braços e pernas)."
    );

    companion object {
        fun fromStorage(value: String?): BgRemovalMode =
            entries.firstOrNull { it.storageValue == value } ?: SMART_EDGE
    }
}

enum class AspectPreset(
    val id: String,
    val label: String,
    val width: Int,
    val height: Int,
    val assetType: AssetType
) {
    SPRITE_512("1:1_512", "1:1 · 512", 512, 512, AssetType.CHARACTER_SPRITE),
    SPRITE_1024("1:1_1024", "1:1 · HD", 1024, 1024, AssetType.CHARACTER_SPRITE),
    SPRITE_PORTRAIT("3:4_768", "3:4 · Alto", 768, 1024, AssetType.CHARACTER_SPRITE),
    PARALLAX_WIDE("16:9_1024", "16:9 · Wide", 1024, 576, AssetType.BACKGROUND_PARALLAX),
    PARALLAX_4_3("4:3_1024", "4:3 · Clássico", 1024, 768, AssetType.BACKGROUND_PARALLAX),
    PARALLAX_VERTICAL("9:16_576", "9:16 · Mobile", 576, 1024, AssetType.BACKGROUND_PARALLAX);

    val estimatedNeurons: Int
        get() {
            val tilesX = (width + 511) / 512
            val tilesY = (height + 511) / 512
            return (tilesX * tilesY * 26.05f).toInt()
        }

    companion object {
        fun forType(type: AssetType): List<AspectPreset> = entries.filter { it.assetType == type }
        fun byId(id: String): AspectPreset = entries.firstOrNull { it.id == id } ?: SPRITE_512
    }
}

enum class PreviewBackdrop(val labelPt: String) {
    CHECKER("Quadriculado"),
    DARK("Escuro"),
    LIGHT("Claro"),
    MINT_TEST("Teste cor")
}

enum class ReferenceMode(val labelPt: String, val helperPt: String) {
    PRESERVE_IDENTITY(
        labelPt = "Manter identidade",
        helperPt = "Preserva rosto, roupas, cores e texturas; altera só a pose ou ação pedida."
    ),
    RESTYLE(
        labelPt = "Reestilizar",
        helperPt = "Aplica o preset de estilo escolhido por cima da imagem de referência."
    )
}

enum class GenerationEngine(
    val modelId: String,
    val labelPt: String,
    val shortLabelPt: String,
    val descriptionPt: String,
    val maxRefDimension: Int
) {
    FAST_KLEIN_4B(
        modelId = "@cf/black-forest-labs/flux-2-klein-4b",
        labelPt = "Rápido (Klein 4B)",
        shortLabelPt = "4B Rápido",
        descriptionPt = "Econômico para testar várias ideias por dia",
        maxRefDimension = 768
    ),
    PRECISION_KLEIN_9B(
        modelId = "@cf/black-forest-labs/flux-2-klein-9b",
        labelPt = "Precisão (Klein 9B)",
        shortLabelPt = "9B Preciso",
        descriptionPt = "Mais fiel em poses e identidade (~7/dia grátis)",
        maxRefDimension = 1024
    );

    fun estimateNeurons(width: Int, height: Int, hasReference: Boolean): Int {
        return when (this) {
            FAST_KLEIN_4B -> {
                val tilesX = (width + 511) / 512
                val tilesY = (height + 511) / 512
                val outputCost = (tilesX * tilesY * 26.05f).toInt()
                val inputCost = if (hasReference) 11 else 0
                outputCost + inputCost
            }

            PRECISION_KLEIN_9B -> {
                val megapixels = (width.toFloat() * height.toFloat()) / 1_048_576f
                val extraMp = (megapixels - 1f).coerceAtLeast(0f)
                val outputCost = (1363.64f + extraMp * 181.82f).toInt()
                val inputCost = if (hasReference) 182 else 0
                outputCost + inputCost
            }
        }
    }
}

@Immutable
data class StylePreset(
    val id: String,
    val namePt: String,
    val subtitlePt: String,
    val descriptionPt: String,
    val promptSuffix: String,
    val spriteTipPt: String,
    val parallaxTipPt: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val chipTag: String
)

object StyleCatalog {
    val presets: List<StylePreset> = listOf(
        StylePreset(
            id = "pixel_16",
            namePt = "Pixel Art 16-bit",
            subtitlePt = "Era SNES / GBA",
            descriptionPt = "Pixels nítidos, contorno escuro sutil e paleta vibrante e controlada.",
            promptSuffix = "crisp 16-bit pixel art game asset, SNES style, clean dark pixel outline, limited cohesive color palette, sharp hard pixel edges, no anti-aliasing blur, no text",
            spriteTipPt = "Use descrições diretas de arma, capa e cor principal.",
            parallaxTipPt = "Peça 'horizonte em camadas' para facilitar repetição lateral.",
            accentHex = 0xFFFF6B1A,
            secondaryHex = 0xFF5A2508,
            chipTag = "16-BIT"
        ),
        StylePreset(
            id = "lowpoly_neon",
            namePt = "Low-Poly Neon",
            subtitlePt = "Facetado prismático",
            descriptionPt = "Polígonos triangulares nítidos com cores vibrantes e reflexos neon.",
            promptSuffix = "stylized sculptural low-poly triangulated polygon game art, crisp flat-shaded triangular facets forming anatomy clothing and props, iridescent holographic neon cyan and hot magenta rim lighting with subtle violet bounce facets across planes, vibrant saturated chromatic palette, sharp crystalline edges, clean readable silhouette, modern indie 3D-inspired 2D sprite render, no text",
            spriteTipPt = "Descreva roupas marcantes, pose e acessório — as facetas neon realçam bordas e tecidos.",
            parallaxTipPt = "Use formas geométricas angulares com névoa escura e luzes ciano/magenta no horizonte.",
            accentHex = 0xFFFF2EA6,
            secondaryHex = 0xFF00D4FF,
            chipTag = "LOW-POLY"
        ),
        StylePreset(
            id = "pixel_32",
            namePt = "Pixel Art 32-bit",
            subtitlePt = "Indie detalhado",
            descriptionPt = "Rico em texturas, iluminação dramática e dithering refinado.",
            promptSuffix = "detailed 32-bit modern indie pixel art, rich shading and rim lighting, expressive silhouette, vibrant game art direction, crisp pixel clusters, no text",
            spriteTipPt = "Descreva materiais (couro, metal, cristal) para realçar o brilho.",
            parallaxTipPt = "Combine clima (névoa, chuva, crepúsculo) com profundidade.",
            accentHex = 0xFFFFA53D,
            secondaryHex = 0xFF663C0E,
            chipTag = "32-BIT"
        ),
        StylePreset(
            id = "cartoon_cel",
            namePt = "Cartoon / Cel",
            subtitlePt = "Traço limpo 2D",
            descriptionPt = "Contornos marcantes, formas expressivas e sombras planas.",
            promptSuffix = "2D cartoon cel-shaded game art, bold clean line art, vibrant flat colors with crisp shadow shapes, stylized appealing proportions, modern indie game aesthetic, no text",
            spriteTipPt = "Destaque silhueta exagerada (botas grandes, elmo icônico).",
            parallaxTipPt = "Mencione 'formas orgânicas simplificadas' para legibilidade.",
            accentHex = 0xFFFFC166,
            secondaryHex = 0xFF5F4118,
            chipTag = "CEL-2D"
        ),
        StylePreset(
            id = "vector_clean",
            namePt = "Vetor Limpo",
            subtitlePt = "Mobile / Casual",
            descriptionPt = "Curvas suaves, alto contraste e leitura perfeita em telas pequenas.",
            promptSuffix = "clean flat vector 2D game illustration, crisp geometric curves, smooth subtle gradients, high visual clarity, polished mobile game art style, no text",
            spriteTipPt = "Ideal para mascotes, naves e heróis de jogos casuais.",
            parallaxTipPt = "Cores contrastantes por plano deixam o parallax super nítido.",
            accentHex = 0xFFC9CDD3,
            secondaryHex = 0xFF3E4249,
            chipTag = "VECTOR"
        ),
        StylePreset(
            id = "painted_fantasy",
            namePt = "Fantasia Pintada",
            subtitlePt = "RPG ilustrado",
            descriptionPt = "Pinceladas suaves, luz cinematográfica e clima épico medieval.",
            promptSuffix = "hand-painted 2D fantasy RPG game art, soft painterly brushwork, warm rim light, magical atmosphere, rich textures, indie adventure aesthetic, no text",
            spriteTipPt = "Cite partículas sutis (brasa, runa, folha) para personalidade.",
            parallaxTipPt = "Use profundidade atmosférica com névoa azulada ao fundo.",
            accentHex = 0xFFE85D32,
            secondaryHex = 0xFF521E11,
            chipTag = "RPG"
        ),
        StylePreset(
            id = "dark_indie",
            namePt = "Dark Indie",
            subtitlePt = "Atmosférico / Metroidvania",
            descriptionPt = "Silhuetas fortes, alto contraste e tons frios misteriosos.",
            promptSuffix = "moody dark indie metroidvania 2D game art, hand-inked gothic silhouettes, dramatic chiaroscuro lighting, muted slate palette with single glowing accent color, no text",
            spriteTipPt = "Aposte em um único detalhe luminoso (olhos, lâmina ou lanterna).",
            parallaxTipPt = "Silhuetas arquitetônicas criam profundidade marcante.",
            accentHex = 0xFF9EA5B0,
            secondaryHex = 0xFF2D2724,
            chipTag = "GOTHIC"
        ),
        StylePreset(
            id = "scifi_neon",
            namePt = "Sci-Fi Neon",
            subtitlePt = "Cyberpunk / Espacial",
            descriptionPt = "Visores brilhantes, armaduras metálicas e reflexos neon.",
            promptSuffix = "stylized 2D sci-fi cyberpunk game art, sleek armored shapes, dark metallic surfaces with neon cyan and magenta emissive accents, crisp modern game render, no text",
            spriteTipPt = "Especifique a cor do brilho (ciano, âmbar ou magenta).",
            parallaxTipPt = "Peça 'cidade distante sob névoa neon' para contraste.",
            accentHex = 0xFFFF823A,
            secondaryHex = 0xFF4B2413,
            chipTag = "CYBER"
        ),
        StylePreset(
            id = "ink_sketch",
            namePt = "Nanquim / Sketch",
            subtitlePt = "Conceito & HQ",
            descriptionPt = "Traços expressivos em tinta com lavagens sutis de aquarela.",
            promptSuffix = "expressive 2D ink linework game concept art with subtle watercolor wash, dynamic comic crosshatching, handcrafted sketchbook aesthetic, clean readable forms, no text",
            spriteTipPt = "Funciona muito bem para heróis estilosos e chefes.",
            parallaxTipPt = "Dê preferência a céus limpos para valorizar o traço.",
            accentHex = 0xFFD9C5AC,
            secondaryHex = 0xFF4A3D31,
            chipTag = "INK"
        )
    )

    fun byId(id: String): StylePreset = presets.firstOrNull { it.id == id } ?: presets.first()
}

object PromptIdeas {
    val spriteSuggestions: List<String> = listOf(
        "Guerreira elfa com armadura de cristal e espada luminosa",
        "Robô explorador compacto com visor ciano e propulsores",
        "Gato mago com chapéu pontudo e cajado de lua crescente",
        "Cavaleiro esqueleto com capa rasgada e lanterna âmbar"
    )

    val parallaxSuggestions: List<String> = listOf(
        "Ruínas antigas na floresta ao pôr do sol com névoa dourada",
        "Cidade cyberpunk noturna com arranha-céus e letreiros neon",
        "Caverna de cristais bioluminescentes azulados subterrânea",
        "Montanhas nevadas épicas sob céu boreal esmeralda"
    )

    val poseSuggestions: List<String> = listOf(
        "Agachado em postura furtiva, joelhos dobrados e tronco baixo",
        "Correndo para a direita em passada larga e dinâmica",
        "Golpe de ataque vigoroso inclinado para frente",
        "Pulando no ar com joelhos recolhidos e braços erguidos",
        "Recuando para trás após levar dano",
        "Caído no chão derrotado em visão lateral"
    )

    val refinementSuggestions: List<String> = listOf(
        "Mudar paleta para gelo e azul safira",
        "Pose de ataque mais dinâmica",
        "Adicionar brilho mágico sutil nas bordas",
        "Versão noturna com iluminação dramática"
    )
}
