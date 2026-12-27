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

export type StrengthMetric = 'hatstats' | 'attack' | 'defense' | 'midfield' | 'loddar_stats' | 'rating' | 'tsi' | 'power_rating';

export interface TeamStrengthRanking {
    metric: StrengthMetric;
    position: number;
    percent: number;
    divisionLevel?: number;
}

interface TeamHeaderRankings {
    season: number;
    round: number;
    previousCountryHatstats?: RoundPosition;
    strengths?: TeamStrengthRanking[];
    ageHighlight?: {
        olderThanPercent: number;
        position: number;
        divisionLevel?: number;
    };
}

export default interface TeamOverviewHeader {
    rankings?: TeamHeaderRankings;
    recentForm: TeamFormMatch[];
    unbeatenStreak?: number;
    fanclubSize?: number;
}
