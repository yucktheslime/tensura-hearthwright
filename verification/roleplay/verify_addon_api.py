"""Check the pinned publisher jars' actual NeoForge mod IDs and public API signatures.
Run with Java 21 javap on PATH, passing the directory of the exact ten addon jars.
No publisher files are included or modified.
"""
import pathlib, subprocess, sys, zipfile, re
root=pathlib.Path(sys.argv[1])
expected={
 "MCA-Colony-Integration-0.1.0-beta.jar":"mca_colony_compat",
 "mca-expressions-NeoForge-1.21.1-v0.6.jar":"mcaexpressions",
 "mcaoutlaws-neoforge-1.21.1-0.3.1.jar":"mcaoutlaws",
 "mcapolygamy-neoforge-1.21.1-mca7.7-1.0.0.jar":"mcapolygamy",
 "mca-se-NeoForge-1.21.1-v1.0.2.jar":"mcasocial",
 "mcacapitals-1.3.5.jar":"mcacapitals",
 "mcaconversations-neoforge-2.1.3-1.21.1.jar":"mcaconversations",
 "mcacrime-1.0.6.jar":"mcacrime",
 "mcakingdoms-0.6.2.jar":"mcakingdoms",
 "mcaquests-2.0.6.jar":"mcaquests",
}
checks=0
for filename,mod in expected.items():
    with zipfile.ZipFile(root/filename) as z:
        found=re.search(r'^modId\s*=\s*"([^"]+)"',z.read('META-INF/neoforge.mods.toml').decode(),re.M)
        assert found and found.group(1)==mod,filename
        checks+=1
def signatures(filename,cls,methods):
    global checks
    output=subprocess.check_output(['javap','-public','-classpath',str(root/filename),cls],text=True)
    for signature in methods:
        assert signature in output,cls+' '+signature
        checks+=1
signatures('mcaquests-2.0.6.jar','dev.otectus.mcaquests.api.McaQuestsApi',[
 'openCommissionMenu(net.minecraft.server.level.ServerPlayer, net.minecraft.world.entity.Entity, java.util.Set<net.minecraft.resources.ResourceLocation>)',
 'registerObjective(', 'registerCondition(', 'registerReward(', 'readCompletionReceipts('])
signatures('mcaquests-2.0.6.jar','dev.otectus.mcaquests.api.narrative.NarrativeApi',[
 'openCircumstance(net.minecraft.server.MinecraftServer, net.minecraft.resources.ResourceLocation, java.lang.String, java.lang.String, java.lang.String, net.minecraft.resources.ResourceLocation, java.util.OptionalInt, int, int, long, java.lang.String, java.lang.String, java.util.UUID)',
 'resolveCircumstance(net.minecraft.server.MinecraftServer, java.util.UUID, java.lang.String, java.util.UUID)',
 'availableOpportunities(net.minecraft.server.MinecraftServer)'])
signatures('mcaconversations-neoforge-2.1.3-1.21.1.jar','dev.otectus.mcaconversations.api.v1.spi.SocialExtensionRegistry',[
 'registerTopicProvider(', 'registerContextProvider(', 'registerCustomDialogueAction(', 'registerCinematicGuiExtension('])
signatures('mcakingdoms-0.6.2.jar','dev.otectus.mcakingdoms.api.KingdomsService',[
 'getResidence(net.minecraft.world.entity.Entity)', 'getSettlementAt(net.minecraft.server.level.ServerLevel, net.minecraft.core.BlockPos)'])
signatures('mcacrime-1.0.6.jar','dev.otectus.mcacrime.api.McaCrimeApi',[
 'isWanted(net.minecraft.server.level.ServerPlayer)', 'serviceRefusal(net.minecraft.server.level.ServerLevel, net.minecraft.world.entity.Entity, java.util.UUID, java.lang.String)'])
# Every call the stories make: python3 -I tools/stories/check_calls.py <the pinned mcaquests jar> <the pinned MCA jar>
print(f'Pinned add-on ID / public signature checks: {checks} passed')
