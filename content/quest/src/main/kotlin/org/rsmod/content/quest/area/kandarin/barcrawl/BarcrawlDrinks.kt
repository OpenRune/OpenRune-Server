package org.rsmod.content.quest.area.kandarin.barcrawl

import org.rsmod.api.config.constants
import org.rsmod.api.invtx.invTakeFee
import org.rsmod.api.player.dialogue.Dialogue
import org.rsmod.api.player.output.CamShakeAxis
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.game.hit.HitType

private const val REQUEST = "I'm doing Alfred Grimhand's Barcrawl."

private const val HURT_SOUND_DELAY = 20
private val HURT_SOUNDS_A =
    listOf("synth.human_hit_1", "synth.human_hit_2", "synth.human_hit_3", "synth.human_hit_4")
private val HURT_SOUNDS_B = listOf("synth.female_hit_1", "synth.female_hit_2")

/** Orders the drink [bar] serves to people on the barcrawl, and has the card signed for it. */
suspend fun Dialogue.orderBarcrawlDrink(bar: BarcrawlBar) {
    when (bar) {
        BarcrawlBar.BlueMoon -> gutrot()
        BarcrawlBar.Blurberry -> fireToadBlast()
        BarcrawlBar.DeadMansChest -> supergrog()
        BarcrawlBar.DragonInn -> fireBrandy()
        BarcrawlBar.FlyingHorse -> heartStopper()
        BarcrawlBar.ForestersArms -> liverbaneAle()
        BarcrawlBar.JollyBoar -> oldeSuspiciouse()
        BarcrawlBar.KaramjaSpirits -> apeBiteLiqueur()
        BarcrawlBar.RisingSun -> handOfDeath()
        BarcrawlBar.RustyAnchor -> blackSkullAle()
    }
}

private suspend fun Dialogue.gutrot() {
    chatPlayer(happy, REQUEST)
    chatNpc(sad, "Oh no not another of you guys. These barbarian barcrawls cause too much damage to my bar.")
    chatNpc(neutral, "You're going to have to pay 50 gold for the Uncle Humphrey's Gutrot.")
    if (!pay(50, "I don't have 50 coins.")) return
    access.mes("You buy some Uncle Humphrey's Gutrot.")
    delay(3)
    access.mes("You drink the Uncle Humphrey's Gutrot.")
    delay(3)
    access.mes("Your insides feel terrible.")
    access.drain("stat.attack", "stat.defence", "stat.strength", "stat.smithing")
    delay(3)
    access.mes("The bartender signs your card.")
    BarcrawlBar.BlueMoon.sign(player)
    delay(3)
    access.say("Blearrgh!")
    access.hurt(hitpointsPercent = 3)
}

private suspend fun Dialogue.fireToadBlast() {
    chatPlayer(neutral, REQUEST)
    chatNpc(neutral, "Ah, you've come to the best stop on your list! I'll give you my famous Fire Toad Blast! It'll cost you 10 coins.")
    if (!pay(10, "I don't have 10 coins right now.")) return
    access.spam("You buy a Fire Toad Blast.")
    delay(3)
    access.spam("Your mouth and throat burn as you gulp it down.")
    delay(3)
    access.mes("Blurberry signs your card.")
    BarcrawlBar.Blurberry.sign(player)
    delay(3)
    access.hurt(hitpointsPercent = 5)
    chatPlayer(confused, "Danks bery mush...")
}

private suspend fun Dialogue.supergrog() {
    chatPlayer(happy, REQUEST)
    chatNpc(happy, "Haha time to be breaking out the old Supergrog. That'll be 15 coins please.")
    if (!pay(15, "Sorry I don't have 15 coins.")) return
    access.mes("The bartender serves you a glass of strange thick dark liquid.")
    delay(3)
    access.spam("You wince and drink it.")
    delay(4)
    access.spam("You stagger backwards.")
    access.drain("stat.attack", "stat.defence", "stat.prayer", "stat.cooking", "stat.herblore")
    delay(3)
    access.mes("You think you see 2 bartenders signing 2 barcrawl cards.")
    BarcrawlBar.DeadMansChest.sign(player)
}

private suspend fun Dialogue.fireBrandy() {
    chatPlayer(happy, REQUEST)
    chatNpc(happy, "I suppose you'll be wanting some Fire Brandy. That'll cost you 12 coins.")
    if (!pay(12, "Sorry I don't have 12 coins.")) return
    access.mes("The bartender hands you a small glass and sets light to the contents.")
    delay(3)
    access.spam("You blow out the flame and drink it.")
    delay(4)
    access.spam("Your vision blurs and you stagger slightly.")
    access.drain("stat.attack", "stat.defence", percent = 10)
    delay(3)
    access.mes("You can just about make out the bartender signing your barcrawl card.")
    BarcrawlBar.DragonInn.sign(player)
}

private suspend fun Dialogue.heartStopper() {
    chatPlayer(happy, REQUEST)
    chatNpc(happy, "Fancy a bit of Heart Stopper then do you? It'll only be 8 coins.")
    if (!pay(8, "Sorry, I don't have 8 coins.")) return
    access.mes("The bartender hands you a shot of Heart Stopper.")
    delay(3)
    access.spam("You grimace and drink it.")
    delay(4)
    access.spam("You clutch your chest.")
    delay(3)
    access.mes("Through your tears you see the bartender...")
    access.mes("signing your barcrawl card")
    BarcrawlBar.FlyingHorse.sign(player)
    access.hurt(hitpointsPercent = 25)
}

private suspend fun Dialogue.liverbaneAle() {
    chatPlayer(happy, REQUEST)
    chatNpc(neutral, "Oh you're a barbarian then. Now which of these barrels contained the Liverbane Ale? That'll be 18 coins please.")
    if (!pay(18, "Sorry, I don't have 18 coins.")) return
    access.mes("The bartender gives you a glass of Liverbane Ale.")
    delay(3)
    access.spam("You gulp it down.")
    delay(4)
    access.mes("The room seems to be swaying.")
    access.drain("stat.attack", "stat.defence", "stat.woodcutting", "stat.fletching", "stat.firemaking")
    delay(3)
    access.mes("The bartender scrawls his signature on your card.")
    BarcrawlBar.ForestersArms.sign(player)
}

private suspend fun Dialogue.oldeSuspiciouse() {
    chatPlayer(neutral, REQUEST)
    chatNpc(neutral, "Ah, there seems to be a fair few doing that one these days. My supply of Olde Suspiciouse is starting to run low, it'll cost you 10 coins.")
    if (!pay(10, "I don't have 10 coins right now.")) return
    access.spam("You buy a pint of Olde Suspiciouse.")
    delay(3)
    access.spam("You gulp it down.")
    delay(3)
    access.spam("Your head is spinning.")
    access.drain("stat.attack", "stat.defence", "stat.magic", "stat.crafting", "stat.mining")
    delay(3)
    access.mes("The bartender signs your card.")
    BarcrawlBar.JollyBoar.sign(player)
    delay(3)
    chatPlayer(confused, "Thanksh very mush...")
}

private suspend fun Dialogue.apeBiteLiqueur() {
    chatPlayer(neutral, REQUEST)
    chatNpc(neutral, "Ah, you'll be wanting some Ape Bite Liqueur then. It's got a lovely banana taste, and it'll only cost you 7 coins.")
    if (!pay(7, "I don't have 7 coins right now.")) return
    access.spam("You buy some Ape Bite Liqueur.")
    delay(3)
    access.spam("You swirl it around and swallow it.")
    delay(3)
    access.mes("Zembo signs your card.")
    BarcrawlBar.KaramjaSpirits.sign(player)
    delay(3)
    chatPlayer(confused, "Mmmmm, dat was luverly...")
}

private suspend fun Dialogue.handOfDeath() {
    chatPlayer(happy, REQUEST)
    chatNpc(laugh, "Heehee, this'll be fun!")
    chatNpc(shifty, "You'll be after our Hand of Death cocktail, then. Lots of expensive parts to the cocktail, though, so it will cost you 70 coins.")
    if (!pay(70, "I don't have that much money on me.")) return
    access.spam("You buy a Hand of Death cocktail.")
    delay(3)
    access.spam("You drink the cocktail.")
    access.drain("stat.attack", "stat.defence", "stat.ranged", "stat.fishing")
    delay(3)
    access.spam("You stumble around the room.")
    access.camShake(CamShakeAxis.LEFT_RIGHT, random = 0, amplitude = 15, rate = 2)
    delay(4)
    access.camReset()
    access.mes("${npcVisType.name} giggles and signs your card.")
    BarcrawlBar.RisingSun.sign(player)
    access.hurt(hitpointsPercent = 3)
}

private suspend fun Dialogue.blackSkullAle() {
    chatPlayer(happy, REQUEST)
    chatNpc(confused, "Are you sure?  You look a bit skinny for that.")
    chatPlayer(neutral, "Just give me whatever I need to drink here.")
    chatNpc(happy, "Ok one Black Skull Ale coming up, 8 coins please.")
    if (!pay(8, "I don't have 8 coins with me.")) return
    access.spam("You buy a Black Skull Ale.")
    BarcrawlBar.RustyAnchor.sign(player)
    delay(3)
    access.spam("You drink your Black Skull Ale...")
    delay(3)
    access.spam("Your vision blurs.")
    delay(3)
    access.mes("The bartender signs your card.")
    access.say("Hiccup!")
}

private suspend fun Dialogue.pay(price: Int, refusal: String): Boolean {
    if (!player.invTakeFee(price)) {
        chatPlayer(sad, refusal)
        return false
    }
    access.ifCloseChat()
    return true
}

/** Takes 5 levels plus [percent] of the current level, unlike `statDrain` which uses the base. */
private fun ProtectedAccess.drain(vararg stats: String, percent: Int = 5) {
    for (stat in stats) {
        statSub(stat, constant = 5 + stat(stat) * percent / 100, percent = 0)
    }
}

private fun ProtectedAccess.hurt(hitpointsPercent: Int) {
    val damage = stat("stat.hitpoints") * hitpointsPercent / 100
    takeInstantHit(HitType.Typeless, damage)
    if (damage > 0) {
        val bodyB = player.appearance.bodyType == constants.bodytype_b
        soundSynth(random.pick(if (bodyB) HURT_SOUNDS_B else HURT_SOUNDS_A), delay = HURT_SOUND_DELAY)
    }
}
