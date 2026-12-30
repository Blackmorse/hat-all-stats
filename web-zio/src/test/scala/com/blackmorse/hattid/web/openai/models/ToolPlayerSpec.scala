package com.blackmorse.hattid.web.openai.models

import chpp.ResponseParser
import chpp.players.PlayersRequest
import chpp.players.models.{Player, PlayerSkills}
import zio.json.*
import zio.test.*

import scala.xml.NodeSeq

object ToolPlayerSpec extends ZIOSpecDefault {
  def spec = suite("ToolPlayer")(
    test("parses the loader's stamina-only roster without inventing skills") {
      val player = parsePlayer(NodeSeq.Empty)
      val json = ToolPlayer.fromChppPlayer(player).toJson

      assertTrue(
        player.playerSkills == PlayerSkills(8, None, None, None, None, None, None, None),
        json.contains("\"staminaSkill\":8"),
        !json.contains("\"keeperSkill\""),
      )
    },
    test("keeps skill values supplied by CHPP") {
      val player = parsePlayer(
        <Skills>
          <KeeperSkill>1</KeeperSkill>
          <PlaymakerSkill>2</PlaymakerSkill>
          <ScorerSkill>3</ScorerSkill>
          <PassingSkill>4</PassingSkill>
          <WingerSkill>5</WingerSkill>
          <DefenderSkill>6</DefenderSkill>
          <SetPiecesSkill>7</SetPiecesSkill>
        </Skills>.child
      )
      val json = ToolPlayer.fromChppPlayer(player).toJson

      assertTrue(
        player.playerSkills == PlayerSkills(8, Some(1), Some(2), Some(3), Some(4), Some(5), Some(6), Some(7)),
        json.contains("\"keeperSkill\":1"),
        json.contains("\"setPiecesSkill\":7"),
      )
    },
  )

  private def parsePlayer(skills: NodeSeq): Player = {
    val response =
      <HattrickData>
        <FileName>players.xml</FileName>
        <Version>2.4</Version>
        <IsYouth>False</IsYouth>
        <ActionType>view</ActionType>
        <IsPlayingMatch>False</IsPlayingMatch>
        <Team>
          <TeamID>1</TeamID>
          <TeamName>Test Team</TeamName>
          <PlayerList>
            <Player>
              <PlayerID>1</PlayerID>
              <FirstName>Test</FirstName>
              <NickName></NickName>
              <LastName>Player</LastName>
              <PlayerNumber>1</PlayerNumber>
              <Age>22</Age>
              <AgeDays>40</AgeDays>
              <ArrivalDate>2025-05-13 14:23:00</ArrivalDate>
              <OwnerNotes></OwnerNotes>
              <TSI>410</TSI>
              <PlayerForm>3</PlayerForm>
              <Statement></Statement>
              <Experience>1</Experience>
              <Loyalty>20</Loyalty>
              <MotherClubBonus>True</MotherClubBonus>
              <Leadership>7</Leadership>
              <Salary>2900</Salary>
              <IsAbroad>0</IsAbroad>
              <Agreeability>0</Agreeability>
              <Aggressiveness>0</Aggressiveness>
              <Honesty>2</Honesty>
              <LeagueGoals>0</LeagueGoals>
              <CupGoals>0</CupGoals>
              <FriendliesGoals>0</FriendliesGoals>
              <CareerGoals>0</CareerGoals>
              <CareerHattricks>0</CareerHattricks>
              <MatchesCurrentTeam>8</MatchesCurrentTeam>
              <GoalsCurrentTeam>0</GoalsCurrentTeam>
              <Specialty>1</Specialty>
              <TransferListed>0</TransferListed>
              <NationalTeamID>0</NationalTeamID>
              <CountryID>55</CountryID>
              <Caps>0</Caps>
              <CapsU20>0</CapsU20>
              <Cards>0</Cards>
              <InjuryLevel>-1</InjuryLevel>
              <StaminaSkill>8</StaminaSkill>
              {skills}
            </Player>
          </PlayerList>
        </Team>
      </HattrickData>

    val request = PlayersRequest(teamId = Some(1L), includeMatchInfo = Some(true))
    ResponseParser.parseResponse(request, response.toString).team.playerList.head
  }
}
