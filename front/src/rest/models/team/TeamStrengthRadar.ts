export interface StrengthProfile {
    attack: number;
    defense: number;
    midfield: number;
}

export interface StrengthComparison {
    club?: StrengthProfile;
    division?: StrengthProfile;
    series?: StrengthProfile;
    leader?: StrengthProfile;
}

export default interface TeamStrengthRadar {
    season: number;
    round?: number;
    leaderName?: string;
    seasonAverage: StrengthComparison;
    latestRound: StrengthComparison;
}
