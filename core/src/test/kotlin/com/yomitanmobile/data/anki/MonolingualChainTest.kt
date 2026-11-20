package com.yomitanmobile.data.anki

import com.yomitanmobile.domain.model.WordEntry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonolingualChainTest {

    private fun word(expression: String, reading: String, vararg definitions: String) =
        WordEntry(expression = expression, reading = reading, definitions = definitions.toList())

    private val pixiv = listOf(
        word("猫", "ねこ", "ネコ科の動物。"),
        word("どきどき", "どきどき", "「ドキドキ」の表記揺れ")
    )
    private val obunsha = listOf(
        word("どきどき", "どきどき", "激しい運動や不安などで心臓の鼓動が速くなるさま。"),
        word("走る", "はしる", "足を速く動かして進む。")
    )

    private fun run(entries: List<WordEntry>, asked: MutableList<Pair<String, List<String>>> = ArrayList()) = runBlocking {
        MonolingualChain.apply(entries, listOf("Pixiv", "旺文社"), lookup = { name, expressions ->
            asked += name to expressions
            (if (name == "Pixiv") pixiv else obunsha).filter { it.expression in expressions }
        })
    }

    @Test
    fun `first dictionary that has the word answers, the next only for the rest`() {
        val asked = ArrayList<Pair<String, List<String>>>()
        val out = run(listOf(word("猫", "ねこ", "cat"), word("走る", "はしる", "to run")), asked)
        assertEquals(listOf("ネコ科の動物。"), out[0].definitions)
        assertEquals("Pixiv", out[0].meaningSource)
        assertEquals(listOf("足を速く動かして進む。"), out[1].definitions)
        assertEquals("旺文社", out[1].meaningSource)
        assertEquals(listOf("旺文社" to listOf("走る")), asked.drop(1))
    }

    @Test
    fun `a spelling pointer counts as lacking`() {
        val out = run(listOf(word("どきどき", "どきどき", "thump-thump")))
        assertEquals("旺文社", out[0].meaningSource)
    }

    @Test
    fun `an article about a work is skipped for the word's own article, or the next dictionary`() {
        val pixivWithWorks = listOf(
            word("フラストレーション", "フラストレーション", "«曲»", "フラストレーションとは彩音の楽曲の一つ"),
            word("フラストレーション", "フラストレーションすとれーしょん", "現在直面している出来事などに対して欲求不満が生じる事。"),
            word("チョップ", "チョップ", "«プリキュア»", "チョップとは、映画版オリジナルキャラクターである。")
        )
        val out = runBlocking {
            MonolingualChain.apply(
                listOf(word("フラストレーション", "フラストレーション", "frustration"), word("チョップ", "チョップ", "chop")),
                listOf("Pixiv", "旺文社"),
                lookup = { name, expressions ->
                    if (name == "Pixiv") pixivWithWorks.filter { it.expression in expressions }
                    else listOf(word("チョップ", "チョップ", "手刀で打つこと。")).filter { it.expression in expressions }
                }
            )
        }
        assertEquals(listOf("現在直面している出来事などに対して欲求不満が生じる事。"), out[0].definitions)
        assertEquals("旺文社", out[1].meaningSource)
        assertTrue(MonolingualChain.isWorkEntry(listOf("«曲»", "x")))
        assertFalse(MonolingualChain.isWorkEntry(listOf("猫とは«ネコ科»の動物。")))
    }

    @Test
    fun `pointers and navigation pages count as lacking, real definitions do not`() {
        for (pointer in listOf(
            "「ドキドキ」の表記揺れ", "「つる」のカタカナ表記。", "｢籠｣の平仮名読みである表記揺れ。",
            "噂の別表記である。", "うさぎの表記ゆれ。およびキャラクターの別称。",
            "曖昧さ回避。以下のリンク先を参照。", "人名、あるいはキャラクター名。",
            "ぶ‐かつどう〔‐クワツドウ〕【部活動】\n⇒部活", "「アカン」に同じ", "インター‐ハイ\n《(和)inter＋high schoolの略》⇒全国高等学校総合体育大会",
            "そぐわ◦ない〔そぐはない〕\n［連語］《動詞「そぐう」の未然形＋打消しの助動詞「ない」》\n⇒そぐう",
            "インター‐ハイ《(和)inter＋high schoolの略。「インターカレッジ」にまねた造語》⇒全国高等学校総合体育大会",
            "そぐわ◦ない〔そぐはない〕［連語］《動詞「そぐう」の未然形＋打消しの助動詞「ない」》⇒そぐう", "とうきょう‐と〔トウキヤウ‐〕【東京都】\n⇒東京"
        )) assertTrue(pointer, MonolingualChain.isSpellingPointer(pointer))
        for (definition in listOf(
            "ネコ科の動物名。世界中で飼育されている。",
            "さ‐どう〔‐ダウ〕【茶道】\n① ⇒ちゃどう（茶道）\n② 「茶頭 (さどう) 」に同じ。",
            "かく‐とく〔クワク‐〕【獲得】［名］(スル)手に入れること。",
            "表記揺れとは、同じ語が複数の書き方をされること。",
            "「アカン」に同じ。関西で、だめだという意。"
        )) assertFalse(definition, MonolingualChain.isSpellingPointer(definition))
    }

    @Test
    fun `a season note and a haiku after 「X」に同じ still make a pointer`() {
        assertTrue(MonolingualChain.isSpellingPointer("そうま‐とう【走馬灯】\n「回り灯籠 (どうろう) 」に同じ。《季 夏》「―月のひかりをやどしけり／万太郎」"))
        assertTrue(MonolingualChain.isSpellingPointer("げどく‐やく【解毒薬】\n「解毒剤」に同じ。"))
        assertTrue(MonolingualChain.isSpellingPointer("「だいにんき」、「おとなげ」の漢字表記。"))
        assertFalse(MonolingualChain.isSpellingPointer("どろ‐ぬま【泥沼】\n① 泥深い沼。\n② 一度落ちこむと抜け出ることが困難な悪い状況。「泥沼の紛争」"))
    }

    @Test
    fun `Pixiv articles about a character, a tag or a list of senses are off topic`() {
        // Each one is the article a real card would have carried.
        for (article in listOf(
            "サムライスピリッツシリーズの登場人物。",
            "アニメ『ドラゴンボール超』に登場するキャラクター。",
            "主にゲーム「ファイアーエムブレム 烈火の剣」の登場人物を指す。",
            "･･･えーと･･･「しどろもどろ」とは･･･あー･･･「妖怪ウォッチ」に登場するキャラクター（妖怪）･･･である･･･。",
            "キャラクター名に『月』と『日』という字が入っているキャラクターたちのCP略称。",
            "ここでは、ポケットモンスターシリーズに登場する技の一種について解説。",
            "パカパカとは、以下を指す言葉である。",
            "「お手付き」とは、複数の意味を持つ言葉。",
            "複数の意味を含む言葉。",
            "様々な意味があるが、ここではかつて存在した少女漫画雑誌に関して述べる。",
            "白、黒、灰色のみを使って表現したイラストに付けられるタグ。",
            "くねくねのイラストに付けられるタグ。",
            "堂々とした立ち姿を描いたイラストに付くタグ。",
            "主に日本の男性名およびキャラクター名として使用されている。",
            "シラとは、ヨーロッパ圏の名である。"
        )) assertTrue(article, MonolingualChain.isOffTopic(listOf(article)))
        for (article in listOf(
            "泥でできた沼のこと。転じて、あがいても抜けだせないような事態のこと。",
            "中間の級、または『夏目友人帳』に登場する妖怪キャラクターのコンビ名。",
            "宗教にかかわる職能の人物。ドラゴンクエストシリーズのキャラクター、または職業である「僧侶」を指して使うことが多い。",
            "一般的に幽霊のこと。 あらゆる作品にキャラクターとして登場する。",
            "風を吹く際の効果音、日本特有のリアクションの一つ。もしくはキャラクター名。",
            "有用な無機化学物質を高い割合で含む岩石。「鉱石」タグには宝石やそれに準ずる美しいイラストが多い。",
            "ここでは空想、想像の産物（フィクション）として解説。他の意味としては空中に電線等を掛ける意味がある。",
            "髪形の一つ。本頁では女性のショートボブについて記述する。",
            "ジンとは蒸留酒、精霊、あるいはそれらを元にしたキャラクターの名前である。"
        )) assertFalse(article, MonolingualChain.isOffTopic(listOf(article)))
    }

    @Test
    fun `a word no dictionary has keeps English and no source`() {
        val out = run(listOf(word("犬", "いぬ", "dog")))
        assertEquals(listOf("dog"), out[0].definitions)
        assertEquals("", out[0].meaningSource)
    }

    @Test
    fun `chain setting is one name per line`() {
        assertEquals(listOf("A", "B"), MonolingualChain.parse(MonolingualChain.serialize(listOf("A", " B ", "A"))))
        assertEquals(listOf("三省堂"), MonolingualChain.parse("三省堂"))
    }

    @Test
    fun `refresh keeps a Japanese meaning when the rebuild only has English`() {
        val merged = RefreshMerge.merge(
            mapOf("Meaning" to "ネコ科の動物。SNSでも人気。"),
            mapOf("Meaning" to "cat (esp. the domestic cat, Felis catus)")
        )
        assertEquals("ネコ科の動物。SNSでも人気。", merged["Meaning"])
        assertTrue(RefreshMerge.isJapaneseMeaning("心臓の鼓動が速くなるさま。"))
        assertFalse(RefreshMerge.isJapaneseMeaning("to eat (see 食う)"))
        // English → English still refreshes.
        assertEquals("cat", RefreshMerge.merge(mapOf("Meaning" to "kitty"), mapOf("Meaning" to "cat"))["Meaning"])
    }

    @Test
    fun `the encyclopedia's summary is its text, nothing where it lacks the word or only points elsewhere`() {
        val out = runBlocking {
            MonolingualChain.summaries(
                listOf(word("猫", "ねこ", "cat"), word("走る", "はしる", "to run"), word("どきどき", "どきどき", "thump")),
                listOf("Pixiv"),
                lookup = { _, expressions -> pixiv.filter { it.expression in expressions } }
            )
        }
        assertEquals(listOf("ネコ科の動物。", "", ""), out)
    }

    @Test
    fun `no encyclopedia means no summaries and no lookup`() {
        val out = runBlocking {
            MonolingualChain.summaries(listOf(word("猫", "ねこ", "cat")), emptyList(), lookup = { _, _ -> error("not asked") })
        }
        assertEquals(listOf(""), out)
    }
}
