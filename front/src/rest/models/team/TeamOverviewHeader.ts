export interface TeamFormMatch {
    matchId: number;
    sourceSystem: string;
    opponent: string;
    goalsFor: number;
    goalsAgainst: number;
}

export interface RoundPosition {
    season: number;
    round: number;
    position: number;
}

interface TeamHeaderRankings {
    season: number;
    round: number;
    countryHatstatsPosition: number;
    previousCountryHatstats?: RoundPosition;
    divisionHatstatsPercent?: number;
    seriesHighlight?: {
        position: number;
        metrics: ('hatstats' | 'midfield' | 'defense' | 'attack')[];
    };
    founding?: {
        olderThanPercent: number;
        position: number;
    };
}

export default interface TeamOverviewHeader {
    rankings?: TeamHeaderRankings;
    recentForm: TeamFormMatch[];
    unbeatenStreak?: number;
    fanclubSize?: number;
}
