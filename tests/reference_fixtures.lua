-- Reference tests drive upstream HeadlessWrapper directly and do not call the Android adapter.
local loadOriginal=loadfile
function loadfile(name)
 local f,e=io.open(name,"rb");if not f then return nil,e end
 local s=f:read("*a");f:close()
 if s:sub(1,2)=="#@" then return loadstring((s:gsub("^#@[^\n]*\n","\n",1)),"@"..name) end
 return loadOriginal(name)
end
function dofile(name) return assert(loadfile(name))() end
arg={}
package.path="./?.lua;./?/init.lua;../runtime/lua/?.lua;../runtime/lua/?/init.lua"
dofile("HeadlessWrapper.lua")
assert(not launch.promptMsg,tostring(launch.promptMsg))
local json=require("dkjson")
local fields={"Life","Mana","EnergyShield","TotalDPS","CombinedDPS","FullDPS","AverageHit","Speed","CritChance","HitChance","EffectiveBlockChance","BlockChance","EffectiveSpellBlockChance","LifeLeechGainRate","LifeLeechGainPerHit","LifeLeechRateTotal","ShockChanceOnHit","ShockEffectMod","TotalEHP","PhysicalMaximumHitTaken","FireResist","ColdResist","LightningResist","ChaosResist"}
local function snapshot()
 local o=build.calcsTab.mainOutput
 local stats={}
 for _,k in ipairs(fields) do
  local v=o[k]
  if type(v)=="number" and v==v and math.abs(v)<math.huge then stats[k]=v end
 end
 return {stats=stats,xml=assert(build:SaveDB("reference"))}
end
function AndroidRequest(op,payload)
 local ok,ret=xpcall(function()
  newBuild()
  if op=="shock" then
   build.skillsTab:PasteSocketGroup("Spark 20/0  1")
   build.configTab.input.enemyLightningResist=0
   build.configTab.input.customMods="20% chance to block\n+30% to Fire Resistance\n+100 to maximum Life"
  elseif op=="leech" then
   build.skillsTab:PasteSocketGroup("Bone Cage 10/0  1")
   build.configTab.input.enemyLevel=1
   build.configTab.input.customMods="Nearby enemies have 100% less Armour\nYour hits can't be evaded\nNever deal Critical Hits\nLeech 5% of Physical Damage as Life\nLeech 5% of Physical Damage as Mana\nLeech 5% of Physical Damage as Energy Shield\n20% chance to block"
  else error("Unknown fixture") end
  build.configTab:BuildModList()
  build.buildFlag=true
  runCallback("OnFrame")
  assert(not launch.promptMsg,tostring(launch.promptMsg))
  return snapshot()
 end,debug.traceback)
 return json.encode(ok and {ok=true,data=ret} or {ok=false,error=tostring(ret)})
end
