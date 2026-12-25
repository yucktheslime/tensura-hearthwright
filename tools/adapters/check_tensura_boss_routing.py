#!/usr/bin/env python3
"""Check isolated real native Tensura routing probes and exact existing NBT fixture copies."""
from pathlib import Path
import hashlib,sys,re
ROOT=Path(__file__).resolve().parents[2]
PROBE=ROOT/"verification/roleplay-runtime-probe/src/main/java/local/hearthwright/probe"
RES=ROOT/"verification/roleplay-runtime-probe/src/main/resources/data"
DOC=ROOT/"docs/roleplay/TENSURA_CHARYBDIS_ORC_ROUTING_TESTS.md"
passed=0; failures=[]
def check(cond,label):
 global passed
 if cond: passed+=1
 else: failures.append(label)
def main():
 helper=(PROBE/"TensuraBossRoutingProbe.java").read_text()
 ch=(PROBE/"CharybdisRoutingProbe.java").read_text()
 orc=(PROBE/"OrcRoutingProbe.java").read_text()
 both=helper+ch+orc
 check('@GameTestHolder("hearthwright_charybdis_probe")' in ch,"distinct Charybdis namespace")
 check('@GameTestHolder("hearthwright_orc_probe")' in orc,"distinct Orc namespace")
 check("@GameTestHolder" not in helper,"no accidental shared namespace")
 check(ch.count('@GameTest(')==2 and orc.count('@GameTest(')==1,"two Charybdis tests and one Orc")
 for ns in ("hearthwright_charybdis_probe","hearthwright_orc_probe"):
  file=RES/ns/"structure/floor.nbt"
  check(file.is_file(),"exact existing floor fixture copied: "+ns)
  if file.is_file():
   data=file.read_bytes()
   digest=hashlib.sha1(b"blob "+str(len(data)).encode()+bytes([0])+data).hexdigest()
   check(digest=="2886aea7e586c43ed7d3ad977f325baaf3be4e29","exact existing floor Git blob: "+ns)
 for exact in ["tensura:charybdis","tensura:orc_lord","tensura:orc_disaster","megalodon_charybdis","orc_lord_famine_march","MobSpawnType.COMMAND","playerAttack(witness)","areEntitiesLoaded(","isPositionEntityTicking(","!boss.isRemoved()&&boss.isAlive()","level.getEntity(original)==boss","ledger.recent().stream()","death.player().equals(witness.getUUID())","death.position()!=null","ledger.publishedCircumstance(death.entity())","!ledger.reserve(death,99,now,2)","NarrativeApi","giverNpcUuid","level.setDayTime(18000)","level.setDayTime(6000)","Scope.REGION","Scope.WORLD","!ledger.cooledForStory(other","!ledger.claimed(other.entity())","hearthwright.orc_probe.disaster_first"]:
  check(exact in both,"real native/isolated gate: "+exact)
 for bad in [r"\.setHealth\s*\(",r"new\s+EncounterEvidenceData\.ObservedDeath\s*\(",r"\.die\s*\(",r"LivingDeathEvent",r"NeoForge\.EVENT_BUS\.post\s*\(",r"net\.minecraft\.client\."]:
  check(re.search(bad,both) is None,"no synthetic death/health/client: "+bad)
 doc=DOC.read_text()
 for pin in ["9476869","e89a4c8d3c67082ce4c21e8f0bf53098cf4cccf1b26499aa1ebb7b38b5540549","hearthwright_charybdis_probe","hearthwright_orc_probe","WORLD cooldown","Runtime CI not yet verified"]:
  check(pin in doc,"documentation pin/status: "+pin)
 for fail in failures: print("FAIL:",fail)
 print(f"Summary: {passed} passed, {len(failures)} failed")
 return 1 if failures else 0
if __name__=="__main__":sys.exit(main())
