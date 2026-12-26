import CountryLevelData from './CountryLevelData'

interface TeamData extends CountryLevelData {
    leagueId: number,
    leagueName: string,
    divisionLevel: number,
    divisionLevelName: string,
    leagueUnitId: number,
    leagueUnitName: string,
    teamId: number,
    teamName: string,
    foundedDate: number,
    foundedSeason: number
}

export default TeamData
