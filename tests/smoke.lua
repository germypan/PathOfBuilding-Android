dofile("app/src/main/assets/lua/CalcTools.lua")
dofile("app/src/main/assets/lua/bridge.lua")
local cases = {
    {100, 50, 30, 195},
    {0, 300, 200, 0},
    {100, 0, 0, 100},
    {200, 100, 100, 800},
    {50, 25, 10, 68.75},
}
for _, v in ipairs(cases) do
    local actual=evaluateFixture(v[1],v[2],v[3])
    assert(math.abs(actual-v[4]) < 1e-8, string.format("expected %s, got %s", v[4],actual))
end
print("PASS: 5 upstream calcLib.val fixtures")
