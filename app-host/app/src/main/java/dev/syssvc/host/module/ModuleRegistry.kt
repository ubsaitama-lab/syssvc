package dev.syssvc.host.module

/**
 * Table-driven registry. Columns:
 * id | category | display name | family | owner class | field | hex offset | kind | static | server
 * offset 0 = unbound (no field in the dump answered to it, so the row greys out and stays dead).
 * kind: S = switch, L = slider.
 */
object ModuleRegistry {

    val categories = listOf("AIM", "ESP", "FIGHT", "MOVE", "WEAPON", "BAN", "LOOT", "MISC", "NET", "VEHICLE")

    private const val TABLE = """
aim.master|AIM|Aimbot master switch|aim|COW.UGCAimAssistEntityRepItem|_repDataMgr|47474747|S|0|0
aim.legit|AIM|Legit aim|aim|COW.UGCAimAssistEntityRepItem|OnAimAssistDistanceChangeEvent|47474757|S|0|0
aim.rage|AIM|Rage aim|aim|COW.UGCAimAssistEntityRepItem|OnAimAssistCenterOffsetChangeEvent|47474767|S|0|0
aim.ai|AIM|AI aim|aim|COW.UGCAimAssistEntityRepItem|k__BackingField|47474777|S|0|0
aim.silent|AIM|Silent aim|aim|||0|S|0|0
aim.magic|AIM|Magic bullet|aim|.WeaponAttributesInfoConfigManager|strongAimAssistShot|1A0|S|0|0
aim.drag|AIM|Drag headshot|aim|.UINIP26SYSStarBoardController|m_HasAutoAim|C8|S|0|0
aim.fov|AIM|Aim FOV|aim|.UINIP26SYSStarBoardController|m_HasAutoAim|C8|L|0|0
aim.smooth|AIM|Aim smoothing|aim|||0|L|0|0
aim.bone|AIM|Aim bone priority|aim|||0|L|0|0
esp.box|ESP|Player boxes|bones|UMA.SkinnedMeshCombiner|s_BoneIndexEntryPool|38|S|1|0
esp.skel|ESP|Skeleton|bones|UMA.SkinnedMeshCombiner|s_BoneIndexEntryPool|38|S|1|0
esp.name|ESP|Name tags|bones|UMA.SkinnedMeshCombiner|animatedBoneNames|38|S|0|0
esp.hp|ESP|Health bars|bones|||0|S|0|0
esp.dist|ESP|Distance tags|bones|||0|S|0|0
esp.weapon|ESP|Weapon tags|bones|.BoneData|boneTransform|47232233|S|0|0
esp.line|ESP|Snap lines|bones|||0|S|0|0
esp.radar|ESP|Radar sweep|bones|||0|S|0|0
esp.loot|ESP|Loot markers|bones|||0|S|0|0
esp.vehicle|ESP|Vehicle markers|bones|||0|S|0|0
fight.god|FIGHT|God mode|health|.CombineTextureKey|MAXHP|98|S|0|0
fight.hpmul|FIGHT|Health multiplier|health|.CombineTextureKey|m_HP|A4|L|0|0
fight.dmgmul|FIGHT|Damage multiplier|damage|.ArcMath|CanTakeDamageGO|38|L|0|0
fight.head|FIGHT|Always headshot|damage|COW.BarrageSingleConfig|HeadShotDamageScale|18|S|0|0
fight.dmgred|FIGHT|Damage reduction|damage|COW.UGCDoubleJumpShoesRepItem|OnDamageReduceChangeEvent|474747FF|L|0|0
fight.revive|FIGHT|Instant revive|health|COW.GamePlay.AIPNHJKMGIN|m_ReviveHP|4747464F|S|0|0
fight.fall|FIGHT|No fall damage|health|||0|S|0|0
fight.regen|FIGHT|HP regen|health|||0|L|0|0
fight.knock|FIGHT|Zero knockback|damage|proto.MatchStats|knockdown_real_damage|418|S|0|0
fight.armor|FIGHT|Armor ignore|damage|COW.ResourceIDDef|UIFX_UIHUDPLAYERARMORSTATS_ARMORDAMAGED|323C|S|1|0
move.speed|MOVE|Speed multiplier|speed|.DarkCircleData|moveSpeedScale|20|L|0|0
move.sprint|MOVE|Sprint boost|speed|COW.GameVarDef|SprintMeleeSpinePitchCompensationBlendSpeed|2FA4|L|1|0
move.air|MOVE|Walk on air|speed|COW.SceneEditVarDef|CrossHairMoveFixSpeed|17C|S|1|0
move.fly|MOVE|Fly|speed|COW.SnowOwlHeightZone|BRWaggorPickupPositionLootFlySpeed|480|S|0|0
move.jump|MOVE|Jump height|speed|COW.SnowOwlHeightZone|SlideJumpOutSpeed|B2C|L|0|0
move.crouch|MOVE|Crouch speed|speed|COW.GameVarDef|CrouchSpeed|114|L|1|0
move.prone|MOVE|Prone speed|speed|||0|L|0|0
move.swim|MOVE|Swim speed|speed|COW.BigHeadDataConfig|swimSurfingSpeed|88|L|0|0
move.slide|MOVE|Slide speed|speed|COW.SnowOwlHeightZone|SlideGetOnSlideRunningSpeed|B08|L|0|0
move.tp|MOVE|Teleport to marker|speed|||0|S|0|0
wpn.recoil|WEAPON|No recoil|recoil|COW.WeaponAttributesInfoConfigManager|adsRecoilPitchCurve|10|S|0|0
wpn.spread|WEAPON|No spread|spread|COW.WeaponAttributesInfoConfigManager|hipShotSpreadCurve|50|S|0|0
wpn.fast|WEAPON|Fast fire|fire|COW.WeaponAttributesInfoConfigManager|dataList|10|S|0|0
wpn.reload|WEAPON|No reload|weapon|COW.SnowOwlHeightZone|EnableReloadWhenClipFull|E74|S|0|0
wpn.ammo|WEAPON|Infinite ammo|weapon|proto.RoomCreateRuleDropDesc|unlimited_ammo_switch|47474777|S|0|0
wpn.mag|WEAPON|Magazine size|weapon|||0|L|0|0
wpn.bspeed|WEAPON|Bullet speed|weapon|||0|L|0|0
wpn.pen|WEAPON|Bullet penetration|weapon|||0|S|0|0
wpn.rate|WEAPON|Fire-rate multiplier|fire|COW.WeaponAttributesInfoConfigManager|item_id|10|L|0|0
wpn.swap|WEAPON|Instant weapon swap|weapon|||0|S|0|0
wpn.flash|WEAPON|No muzzle flash|weapon|||0|S|0|0
wpn.zoom|WEAPON|Scope zoom|weapon|||0|L|0|0
ban.noreason|BAN|Ban without reason|weapon|COW.GameVarDef|AccountBanRecheckTimeoutRange|4758|S|1|1
ban.kick|BAN|Kick from lobby|weapon|||0|S|0|1
ban.spectate|BAN|Force spectate|weapon|||0|S|0|1
ban.info|BAN|Player info dump|weapon|||0|S|0|1
ban.mute|BAN|Mute target|weapon|||0|S|0|1
ban.report|BAN|Report flood|weapon|||0|S|0|1
loot.esp|LOOT|Loot ESP|weapon|COW.GameVarDef|LootForceShowRange|487C|S|1|0
loot.airdrop|LOOT|Airdrop tracker|weapon|COW.GameVarDef|NipAirdropIdleSoundRange|3294|S|1|0
loot.rarity|LOOT|Rarity filter|weapon|||0|L|0|0
loot.radius|LOOT|Auto-pick radius|weapon|||0|L|0|0
loot.dist|LOOT|Item distance|weapon|||0|L|0|0
loot.container|LOOT|Container markers|weapon|COW.GameVarDef|Naru2EggEggEasterTelescopeContainerSearchRange|288|S|1|0
misc.streamer|MISC|Streamer mode|weapon|COW.InGameTeamGoalPathConfigDataItem|StreamerExtraRange|44|S|0|0
net.spoof|NET|Network spoofer|weapon|proto.SocialRecommendLabels|onlinetime_range|18|S|0|1
net.ping|NET|Ping overlay|weapon|.Particle|FarClippingObjRef|28|S|0|1
net.lag|NET|Lag switch|weapon|UMA.TextureMergeRect|_ClipFlag|98|S|0|1
net.region|NET|Region spoof|weapon|COW.TargetSelectionPlayerData|m_MaxClipRegion|4747478F|S|0|1
net.delay|NET|Packet delay|weapon|COW.ModeTemplate|m_DelayedAwakeEclipsedMs|48|L|0|1
net.desync|NET|Desync boost|weapon|||0|L|0|1
veh.speed|VEHICLE|Vehicle speed|vehicle|.CarJumpParam|Acceleration|14|L|0|0
veh.fly|VEHICLE|Vehicle fly|vehicle|||0|S|0|0
veh.dmg|VEHICLE|No vehicle damage|vehicle|||0|S|0|0
veh.fuel|VEHICLE|Infinite fuel|vehicle|.ANGLELIMIT_PROPERTY|fuelInput|12C|S|0|0
veh.handle|VEHICLE|Vehicle handling|vehicle|COW.GameVarDef|VehicleGroundPenetrationFixCarOverdriveMaxSpeedMps|3E4C|L|1|0
veh.boost|VEHICLE|Vehicle boost|vehicle|||0|L|0|0
"""

    val all: List<ModuleSpec> = TABLE.trim().lines()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { row ->
            val c = row.split('|')
            ModuleSpec(
                id = c[0].trim(),
                category = c[1].trim(),
                name = c[2].trim(),
                family = c[3].trim(),
                owner = c[4].trim(),
                field = c[5].trim(),
                offset = c[6].trim().toLong(16),
                kind = if (c[7].trim() == "L") Kind.SLIDER else Kind.SWITCH,
                static = c[8].trim() == "1",
                server = c[9].trim() == "1"
            )
        }

    private val index = all.associateBy { it.id }

    fun byId(id: String): ModuleSpec? = index[id]
    fun byCategory(c: String): List<ModuleSpec> = all.filter { it.category == c }
    fun boundCount(): Int = all.count { it.bound }
}
