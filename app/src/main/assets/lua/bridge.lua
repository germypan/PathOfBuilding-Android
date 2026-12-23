-- Minimal Android adapter; CalcTools.lua is unmodified upstream code.
-- A fixture store, NOT a character's modifier database.
function evaluateFixture(base, increased, morePercent)
    local store = {}
    function store:Sum(kind, cfg, name)
        assert(name == "Damage")
        if kind == "BASE" then return base end
        if kind == "INC" then return increased end
        error("Unsupported modifier type: " .. tostring(kind))
    end
    function store:More(cfg, name)
        assert(name == "Damage")
        return 1 + morePercent / 100
    end
    return calcLib.val(store, "Damage", {})
end
