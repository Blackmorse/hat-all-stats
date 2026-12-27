import type TeamMatch from '../match/TeamMatch';

export default interface ClubBestMatch {
    category: 'bestMatch' | 'strongestOpponent' | 'surprisingWin';
    value: number;
    isCup: boolean;
    matchDate: string;
    teamMatch: TeamMatch;
    homeStars?: number;
    awayStars?: number;
}
