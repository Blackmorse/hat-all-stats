// @vitest-environment jsdom

import { renderToStaticMarkup } from 'react-dom/server'
import { expect, test, vi } from 'vitest'
import RankingParametersProvider from '../../common/ranking/RankingParametersProvider'
import type TeamData from '../../rest/models/leveldata/TeamData'
import type TeamRanking from '../../rest/models/team/TeamRanking'
import TeamLevelDataProps from '../TeamLevelDataProps'
import RankingTable from './RankingTable'

vi.mock('react-plotly.js', () => ({ default: () => null }))

function ranking(rankType: string, season: number, round: number, divisionLevel: number, position: number): TeamRanking {
    return {
        rankType, season, round, divisionLevel,
        hatstats: 150, attack: 50, defense: 50, midfield: 20, loddarStats: 10,
        hatstatsPosition: position,
        attackPosition: position,
        defensePosition: position,
        midfieldPosition: position,
        loddarStatsPosition: position
    } as TeamRanking
}

test.each([
    ['hatstats', RankingParametersProvider.HATSTATS],
    ['attack', RankingParametersProvider.ATTACK],
    ['defense', RankingParametersProvider.DEFENSE],
    ['midfield', RankingParametersProvider.MIDFIELD],
    ['loddar_stats', RankingParametersProvider.LODDAR_STATS]
])('%s links open the ranked round, including diffs from the previous season', (sortingField, parameters) => {
    const html = renderToStaticMarkup(<RankingTable rankingParameters={parameters()} rankingData={{
        teamRankings: [
            ranking('league_id', 95, 14, 4, 650),
            ranking('division_level', 95, 14, 4, 85),
            ranking('league_id', 96, 1, 5, 641),
            ranking('division_level', 96, 1, 5, 82)
        ],
        teamLevelDataProps: new TeamLevelDataProps({
            leagueId: 1000, leagueName: 'Hattrick International', divisionLevel: 5
        } as TeamData),
        leagueTeamsCount: 947,
        divisionLevelTeamsCount: 256
    }} />)

    const doc = new DOMParser().parseFromString(html, 'text/html')
    const links = Array.from(doc.querySelectorAll<HTMLAnchorElement>('a[href*="selectedRow="]'), link => new URL(link.href))

    expect(links.map(link => [link.pathname, Object.fromEntries(link.searchParams)])).toEqual([
        ['/league/1000', { pageName: 'teamHatstats', sortingField, statType: 'statRound', season: '96', round: '1', selectedRow: '641' }],
        ['/league/1000', { pageName: 'teamHatstats', sortingField, statType: 'statRound', season: '95', round: '14', selectedRow: '650' }],
        ['/league/1000/divisionLevel/5', { pageName: 'teamHatstats', sortingField, statType: 'statRound', season: '96', round: '1', selectedRow: '82' }],
        ['/league/1000/divisionLevel/4', { pageName: 'teamHatstats', sortingField, statType: 'statRound', season: '95', round: '14', selectedRow: '85' }]
    ])
})
