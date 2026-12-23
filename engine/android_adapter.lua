-- Android headless adapter. The original PoB modules are loaded unchanged.
local nativeLoadfile=loadfile
function loadfile(path)
    local f,err=io.open(path,"rb")
    if not f then return nil,err end
    local content=f:read("*a"); f:close()
    if content:sub(1,2)=="#@" then
        return loadstring((content:gsub("^#@[^\n]*\n","\n",1)),"@"..path)
    end
    return nativeLoadfile(path)
end
function dofile(path) return assert(loadfile(path))() end
package.path="./?.lua;./?/init.lua;../runtime/lua/?.lua;../runtime/lua/?/init.lua"
arg={}
dofile("_SimpleGraphic.def.lua")
-- Implement only the host functionality needed by offline calculations.
GetTime=HostTime
GetScriptPath=function() return HostRoot end
GetRuntimePath=GetScriptPath
GetUserPath=GetScriptPath
GetWorkDir=GetScriptPath
MakeDir=HostMkdir
Deflate=HostDeflate
Inflate=HostInflate
__callbackTable__={}
function runCallback(name,...)
    local f=__callbackTable__[name]
    if f then return f(...) end
    if __mainObject__ and __mainObject__[name] then return __mainObject__[name](__mainObject__,...) end
end
local req=require
function require(name)
    if name=="lcurl.safe" then return nil end
    return req(name)
end
dofile("Launch.lua")
-- In repo mode manifest has no branch/platform; no updater or online import.
runCallback("OnInit")
runCallback("OnFrame")
local json=require("dkjson")
local xml=require("xml")
local base64=require("base64")
local function current()
    assert(not launch.promptMsg, tostring(launch.promptMsg))
    local b=assert(main.modes.BUILD)
    assert(main.mode=="BUILD" and b.spec and b.calcsTab and b.calcsTab.mainOutput,"Build not initialized or version unsupported")
    return b
end
local function frame()
    runCallback("OnFrame")
    return current()
end
local function recalc(b)
    b.buildFlag=true
    return frame()
end
local function newBuild(name)
    if GlobalCache and GlobalCache.cachedData then wipeGlobalCache() end
    main:ClosePopup()
    main:SetMode("BUILD",false,name or "Nuova build")
    return frame()
end
local function loadXml(text,name)
    assert(type(text)=="string" and #text<=16*1024*1024,"XML too large")
    local root,err=xml.ParseXML(text)
    assert(root and root[1] and root[1].elem=="PathOfBuilding2",err or "Not a PoB2 XML build")
    local found=false
    for _,n in ipairs(root[1]) do
        if type(n)=="table" and n.elem=="Build" then
            assert(n.attrib.targetVersion==liveTargetVersion,"Unsupported build target version")
            found=true
        end
    end
    assert(found,"Missing Build section")
    if GlobalCache and GlobalCache.cachedData then wipeGlobalCache() end
    main:ClosePopup()
    main:SetMode("BUILD",false,name or "Importata",text)
    return frame()
end
local function decodeCode(code)
    code=code:gsub("%s","")
    assert(#code<=24*1024*1024 and code:match("^[%w_+=/%-]+$"),"Paste a PoB2 code or XML, not a URL")
    return assert(Inflate(base64.decode(code:gsub("-","+"):gsub("_","/"))))
end
local outputFields={"Life","Mana","EnergyShield","Spirit","Str","Dex","Int","TotalDPS","CombinedDPS","FullDPS","AverageHit","Speed","CritChance","CritMultiplier","HitChance","EffectiveBlockChance","BlockChance","EffectiveSpellBlockChance","LifeLeechGainRate","LifeLeechGainPerHit","LifeLeechRateTotal","LifeRegenRecovery","ManaLeechGainRate","ShockChanceOnHit","ShockEffectMod","ShockEffect","EnemyShockEffect","TotalEHP","PhysicalMaximumHitTaken","FireMaximumHitTaken","ColdMaximumHitTaken","LightningMaximumHitTaken","ChaosMaximumHitTaken","FireResist","ColdResist","LightningResist","ChaosResist","Armour","Evasion","PhysicalDamageReduction"}
local function finite(v) return type(v)=="number" and v==v and math.abs(v)<math.huge end
local configKeys={enemyLevel={min=1,max=85},enemyFireResist={min=-200,max=100},enemyColdResist={min=-200,max=100},enemyLightningResist={min=-200,max=100},enemyChaosResist={min=-200,max=100}}
local function configState(b)
    local tab=b.configTab
    local conf={}
    for key in pairs(configKeys) do
        conf[key]={value=tab.input[key],default=tab.placeholder[key],explicit=tab.input[key]~=nil}
    end
    conf.boss=tab.input.enemyIsBoss or tab:GetDefaultState("enemyIsBoss")
    return conf
end
local function state(b,withTree)
    local spec=b.spec
    local o=b.calcsTab.mainOutput
    local s={name=b.buildName,level=b.characterLevel,class=spec.curClassName,ascendancy=spec.curAscendClassName,treeVersion=spec.treeVersion,mainGroup=b.mainSocketGroup,stats={},items={},skills={},slots={},classes={},ascendancies={}}
    for _,k in ipairs(outputFields) do if finite(o[k]) then s.stats[k]=o[k] end end
    -- All numeric upstream output fields remain accessible, not just sidebar fields.
    for k,v in pairs(o) do if type(k)=="string" and finite(v) then s.stats[k]=v end end
    s.config=configState(b)
    s.passivePoints,s.ascendPoints=spec:CountAllocNodes()
    for id,c in pairs(spec.tree.classes) do table.insert(s.classes,{id=id,name=c.name,selected=id==spec.curClassId}) end
    table.sort(s.classes,function(a,b) return a.id<b.id end)
    for id,c in pairs(spec.curClass.classes) do table.insert(s.ascendancies,{id=id,name=c.name,selected=id==spec.curAscendClassId}) end
    table.sort(s.ascendancies,function(a,b) return a.id<b.id end)
    for _,id in ipairs(b.itemsTab.itemOrderList) do
        local it=b.itemsTab.items[id]
        if it then table.insert(s.items,{id=id,name=it.name or it.baseName or tostring(id),base=it.baseName or "",raw=it.raw or ""}) end
    end
    for _,slot in ipairs(b.itemsTab.orderedSlots) do
        if not slot.nodeId and slot.slotName then table.insert(s.slots,{name=slot.slotName,item=slot.selItemId or 0}) end
    end
    for i,g in ipairs(b.skillsTab.socketGroupList) do
        local group={id=i,label=g.label or "",enabled=g.enabled~=false,generated=not not (g.source or g.sourceItem or g.sourceNode),gems={}}
        for _,gem in ipairs(g.gemList or {}) do
            table.insert(group.gems,{name=gem.nameSpec or gem.skillId or "?",level=gem.level or 0,quality=gem.quality or 0,enabled=gem.enabled~=false,error=gem.error or ""})
        end
        table.insert(s.skills,group)
    end
    if withTree then
        s.nodes={}
        -- Export connector geometry from the pinned upstream tree, without fetching artwork.
        local centers={}
        for id,n in pairs(spec.nodes) do
            for _,connection in ipairs(n.connections or {}) do
                local q=spec.nodes[connection.id]
                if q and id~=q.id and finite(n.x) and finite(n.y) and finite(q.x) and finite(q.y) then
                    local cx,cy
                    local orbit=connection.orbit or 0
                    if orbit~=0 and spec.tree.orbitRadii[math.abs(orbit)+1] then
                        local r=spec.tree.orbitRadii[math.abs(orbit)+1]*spec.tree.scaleImage
                        local dx,dy=q.x-n.x,q.y-n.y
                        local d=math.sqrt(dx*dx+dy*dy)
                        if d>0 and d<2*r then
                            local perp=math.sqrt(r*r-d*d/4)*(orbit>0 and 1 or -1)
                            cx=n.x+dx/2+perp*dy/d
                            cy=n.y+dy/2-perp*dx/d
                        end
                    elseif n.g and n.g==q.g and n.o==q.o and n.group then
                        cx=n.group.x*spec.tree.scaleImage
                        cy=n.group.y*spec.tree.scaleImage
                    end
                    if finite(cx) and finite(cy) then
                        local lo,hi=math.min(id,q.id),math.max(id,q.id)
                        centers[lo]=centers[lo] or {}
                        centers[lo][tostring(hi)]={cx,cy}
                    end
                end
            end
        end
        for id,n in pairs(spec.nodes) do
            if finite(n.x) and finite(n.y) and type(id)=="number" and n.name and (not n.variantRequirement or spec:IsNodeVariantVisible(n)) then
                local links={}
                for _,other in ipairs(n.linked or {}) do if other.id and other.id>id then table.insert(links,other.id) end end
                table.insert(s.nodes,{id=id,x=n.x,y=n.y,name=n.name,type=n.type or "",allocated=not not n.alloc,reachable=not not n.path,pathLength=n.path and #n.path or 0,free=n.isFreeAllocate~=nil,ascendancy=n.ascendancyName or "",stats=n.sd or {},links=links,arcCenters=centers[id] or {}})
            end
        end
        table.sort(s.nodes,function(a,b) return a.id<b.id end)
    end
    return s
end
local function integer(v) assert(type(v)=="number" and v==math.floor(v),"Integer required"); return v end
local function compareNode(b, id)
    local n=assert(b.spec.nodes[id],"Unknown passive")
    assert(n.type~="ClassStart" and n.type~="AscendClassStart","Class start is not editable")
    local granted=b.calcsTab.mainEnv.grantedPassives[id]
    assert(not granted,"Item-granted node comparison not supported")
    assert(n.alloc or n.path,"Node not reachable")
    local calc, baseline=b.calcsTab:GetMiscCalculator()
    local path=(n.alloc and n.depends) or n.path or {}
    local nodes={}
    for _,node in pairs(path) do nodes[node]=true end
    nodes[n]=true
    local override=n.alloc and {removeNodes=nodes} or {addNodes=nodes}
    local output=calc(override,true)
    local values={}
    for _,key in ipairs(outputFields) do
        if finite(baseline[key]) and finite(output[key]) then
            values[key]={before=baseline[key],after=output[key],delta=output[key]-baseline[key]}
        end
    end
    return {id=id,allocated=not not n.alloc,pathLength=#path,stats=values}
end
local function action(op,p)
    local b=current()
    if op=="state" then return state(b,p.tree) end
    if op=="compareNode" then return compareNode(b,integer(p.id)) end
    if op=="exportXml" then return {xml=assert(b:SaveDB("mobile"))} end
    if op=="exportCode" then return {code=base64.encode(assert(Deflate(assert(b:SaveDB("mobile"))))):gsub("+","-"):gsub("/","_")} end
    if op=="new" then b=newBuild(p.name)
    elseif op=="import" then
        local text=assert(p.text):gsub("^%s+","")
        if text:sub(1,1)~="<" then text=decodeCode(text) end
        b=loadXml(text,p.name)
    elseif op=="level" then
        local l=integer(p.level); assert(l>=1 and l<=100,"Level 1–100")
        b.characterLevelAutoMode=false; b.characterLevel=l; b=recalc(b)
    elseif op=="configNumber" then
        local def=assert(configKeys[p.key],"Unknown configuration option")
        if p.clear then b.configTab.input[p.key]=nil
        else
            local v=integer(p.value);assert(v>=def.min and v<=def.max,"Configuration value outside allowed range")
            b.configTab.input[p.key]=v
        end
        b.configTab:BuildModList(); b=recalc(b)
    elseif op=="configBoss" then
        assert(p.value=="None" or p.value=="Boss" or p.value=="Pinnacle" or p.value=="Uber","Unknown boss type")
        b.configTab.input.enemyIsBoss=p.value
        b.configTab:BuildModList(); b=recalc(b)
    elseif op=="class" then
        local id=integer(p.id); assert(b.spec.tree.classes[id],"Unknown class")
        b.spec:SelectClass(id); b.spec:ResetNodes(); b=recalc(b)
    elseif op=="ascendancy" then
        local id=integer(p.id); assert(b.spec.curClass.classes[id],"Unknown ascendancy")
        b.spec:SelectAscendClass(id); b=recalc(b)
    elseif op=="addItem" then
        assert(type(p.raw)=="string" and #p.raw<65536,"Invalid item text")
        b.itemsTab:SetDisplayItem()
        b.itemsTab:CreateDisplayItemFromRaw(p.raw)
        assert(b.itemsTab.displayItem and b.itemsTab.displayItem.base,"Item base not recognized")
        b.itemsTab:AddDisplayItem(false); b=recalc(b)
    elseif op=="deleteItem" then
        local it=assert(b.itemsTab.items[integer(p.id)],"Unknown item")
        b.itemsTab:DeleteItem(it); b=recalc(b)
    elseif op=="equip" then
        local id=integer(p.id)
        local slot=assert(b.itemsTab.slots[p.slot],"Unknown slot")
        if id~=0 then assert(b.itemsTab:IsItemValidForSlot(assert(b.itemsTab.items[id]),slot.slotName),"Invalid item for slot") end
        slot:SetSelItemId(id); b.itemsTab:PopulateSlots(); b=recalc(b)
    elseif op=="addSkill" then
        assert(type(p.text)=="string" and #p.text<65536,"Invalid skill text")
        local count=#b.skillsTab.socketGroupList
        b.skillsTab:PasteSocketGroup(p.text)
        assert(#b.skillsTab.socketGroupList>count,"No valid skill lines")
        local index=#b.skillsTab.socketGroupList
        local g=b.skillsTab.socketGroupList[index]
        b.skillsTab:ProcessSocketGroup(g)
        for _,gem in ipairs(g.gemList) do assert(gem.gemData or gem.grantedEffect, "Unrecognized gem: "..tostring(gem.nameSpec)) end
        b.mainSocketGroup=index; b=recalc(b)
    elseif op=="mainSkill" then
        local id=integer(p.id); assert(b.skillsTab.socketGroupList[id],"Unknown group")
        b.mainSocketGroup=id; b=recalc(b)
    elseif op=="toggleSkill" then
        local g=assert(b.skillsTab.socketGroupList[integer(p.id)],"Unknown group")
        g.enabled=not g.enabled; b=recalc(b)
    elseif op=="removeSkill" then
        local id=integer(p.id); local g=assert(b.skillsTab.socketGroupList[id],"Unknown group")
        assert(not (g.source or g.sourceItem or g.sourceNode),"Generated skill cannot be removed")
        table.remove(b.skillsTab.socketGroupList,id)
        b.mainSocketGroup=math.max(1,math.min(b.mainSocketGroup,#b.skillsTab.socketGroupList))
        b.skillsTab:SetDisplayGroup(nil); b=recalc(b)
    elseif op=="toggleNode" then
        local id=integer(p.id); local n=assert(b.spec.nodes[id],"Unknown passive")
        assert(n.type~="ClassStart" and n.type~="AscendClassStart","Class start is not editable")
        if n.alloc then b.spec:DeallocNode(n); assert(not n.alloc,"Node not removed")
        else b.spec:AllocNode(n); assert(n.alloc,"Node not reachable") end
        b=recalc(b)
    else error("Unknown operation: "..tostring(op)) end
    return state(b,p.tree or op=="toggleNode")
end
function AndroidRequest(op,text)
    local p,_,err=json.decode(text or "{}")
    if not p or type(p)~="table" then return json.encode({ok=false,error=err or "Invalid JSON"}) end
    local before, beforeName
    if op~="state" and op~="exportXml" and op~="exportCode" and op~="compareNode" then local b=current();before=b:SaveDB("rollback");beforeName=b.buildName end
    local ok,result=xpcall(function() return action(op,p) end,debug.traceback)
    if not ok then
        if before then
            launch.promptMsg=nil
            local good,why=pcall(loadXml,before,beforeName)
            if not good then return json.encode({ok=false,error=tostring(result).." | Restore failure: "..tostring(why)}) end
        end
        return json.encode({ok=false,error=tostring(result)})
    end
    return assert(json.encode({ok=true,data=result}))
end
current()
