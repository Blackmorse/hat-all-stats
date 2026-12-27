import type TeamMatch from './TeamMatch'
import type { MatchRatings } from './TeamMatch'

export default interface SingleMatch {
    homeTeamName: string,
    homeTeamId: number,
    homeGoals?: number,
    awayTeamName: string,
    awayTeamId: number,
    awayGoals?: number,
    matchId?: number,
    homeMatchRatings: MatchRatings,
    awayMatchRatings: MatchRatings
}

export function toSingleMatch(match: TeamMatch): SingleMatch {
    return {
        homeTeamId: match.homeTeam.teamId,
        homeTeamName: match.homeTeam.teamName,
        homeGoals: match.homegoals,
        awayTeamId: match.awayTeam.teamId,
        awayTeamName: match.awayTeam.teamName,
        awayGoals: match.awayGoals,
        matchId: match.matchId,
        homeMatchRatings: match.homeMatchRatings,
        awayMatchRatings: match.awayMatchRatings,
    }
}
