import ax from 'axios';
import { LoadingEnum } from "../../common/enums/LoadingEnum"
import LevelRequest from "../models/request/LevelRequest"
import RestTableData from "../models/RestTableData"
import StatisticsParameters from "../models/StatisticsParameters"
import TeamSalaryTSI from "../models/team/TeamSalaryTSI"
import { createStatisticsParameters, startUrl, parseAxiosResponse, statisticsRequest } from '../Client'
import TeamHatstats from '../models/team/TeamHatstats';
import TeamFanclubFlags from '../models/team/TeamFanclubFlags';
import TeamStreakTrophies from '../models/team/TeamStreakTrophies';
import TeamRankingsStats from '../models/team/TeamRankingsStats';
import type TeamOverviewHeader from '../models/team/TeamOverviewHeader';
import type TeamStrengthRadar from '../models/team/TeamStrengthRadar';
import type { HallOfFameEntry } from '../models/team/HallOfFame';
import type ClubDreamTeamCandidate from '../models/team/ClubDreamTeamCandidate';
import type { ClubDreamTeamCategory } from '../models/team/ClubDreamTeamCandidate';
import type ClubBestMatch from '../models/team/ClubBestMatch';


const axios = ax.create({ baseURL: import.meta.env.VITE_HATTID_SERVER_URL })

export function getTeamLogo(teamId: number): Promise<string | undefined> {
    return axios.get<string | null>(`/api/team/${teamId}/logo`)
        .then(({ data }) => {
            if (!data) return undefined;
            const url = new URL(data, 'https://www.hattrick.org');
            return ['https:', 'http:'].includes(url.protocol) ? url.href : undefined;
        })
        .catch(() => undefined);
}
export function getTeamSalaryTSI(request: LevelRequest,
        statisticsParameters: StatisticsParameters,
        playedInLastMatch: boolean,
        excludeZeroTsi: boolean,
        callback: (loadingEnum: LoadingEnum, entities?: RestTableData<TeamSalaryTSI>) => void) {
    const params = createStatisticsParameters(statisticsParameters)
    axios.get<RestTableData<TeamSalaryTSI>>(startUrl(request) + '/teamSalaryTsi?' + params.toString() + 
            '&playedInLastMatch=' + playedInLastMatch + '&excludeZeroTsi=' + excludeZeroTsi)
        .then(response => parseAxiosResponse(response, callback))
        .catch(_e => callback(LoadingEnum.ERROR))
}

export const getTeamHatstats = statisticsRequest<TeamHatstats>('teamHatstats')

export const getTeamFanclubFlags = statisticsRequest<TeamFanclubFlags>('teamFanclubFlags')

export const getTeamStreakTrophies = statisticsRequest<TeamStreakTrophies>('teamStreakTrophies')

export function getTeamOverviewHeader(teamId: number,
        callback: (loading: LoadingEnum, header?: TeamOverviewHeader) => void) {
    axios.get<TeamOverviewHeader>(`/api/team/${teamId}/overviewHeader`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(() => callback(LoadingEnum.ERROR))
}

export function getTeamStrengthRadar(teamId: number,
        callback: (loading: LoadingEnum, radar?: TeamStrengthRadar) => void) {
    axios.get<TeamStrengthRadar>(`/api/team/${teamId}/strengthRadar`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(() => callback(LoadingEnum.ERROR))
}

export function getTeamHallOfFame(teamId: number,
        callback: (loading: LoadingEnum, records?: HallOfFameEntry[]) => void) {
    axios.get<HallOfFameEntry[]>(`/api/team/${teamId}/hallOfFame`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(() => callback(LoadingEnum.ERROR))
}

export function getClubBestMatches(teamId: number,
        callback: (loading: LoadingEnum, records?: ClubBestMatch[]) => void) {
    axios.get<ClubBestMatch[]>(`/api/team/${teamId}/clubBestMatches`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(() => callback(LoadingEnum.ERROR))
}

export function getClubDreamTeam(teamId: number, dreamTeamType: ClubDreamTeamCategory,
        callback: (loading: LoadingEnum, candidates?: ClubDreamTeamCandidate[]) => void) {
    axios.get<ClubDreamTeamCandidate[]>(`/api/team/${teamId}/dreamTeam`, { params: { dreamTeamType } })
        .then(response => parseAxiosResponse(response, callback))
        .catch(() => callback(LoadingEnum.ERROR))
}

export function getTeamRankings(teamId: number, season: number,
                                 callback: (loadingEnum: LoadingEnum, teamRankingsStats?: TeamRankingsStats) => void) {
    const seasonFilter = (season !== -1) ? `season=${season}` : ""
    axios.get<TeamRankingsStats>(`/api/team/${teamId}/teamRankings?${seasonFilter}`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(_e => callback(LoadingEnum.ERROR))
}

export function getTeamRankingsRange(teamId: number, fromSeason: number, toSeason: number,
                                    callback: (loadingEnum: LoadingEnum, teamRankingsStats?: TeamRankingsStats) => void) {
    const seasonFilter = `fromSeason=${fromSeason}&toSeason=${toSeason}`
    axios.get<TeamRankingsStats>(`/api/team/${teamId}/teamRankingsRange?${seasonFilter}`)
        .then(response => parseAxiosResponse(response, callback))
        .catch(_e => callback(LoadingEnum.ERROR))
}
