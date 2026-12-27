import {useEffect, useState} from 'react'
import {Col, Container, Row} from 'react-bootstrap'
import { useTranslation } from 'react-i18next'
import ExternalMatchLink from '../../common/links/ExternalMatchLink'
import LeagueUnitLink from '../../common/links/LeagueUnitLink'
import TeamLink from '../../common/links/TeamLink'
import {getTeamLogo} from '../../rest/clients/TeamStatsClient'
import SingleMatch from '../../rest/models/match/SingleMatch'
import type TeamSortingKey from '../../rest/models/team/TeamSortingKey'
import MatchSimulatorInfo from './MatchSimulatorInfo'
import { useMatchStars } from './useMatchStars'
import TeamMatchMetaInfo from './TeamMatchMetaInfo'
import TeamMatchRatingsTable from './TeamMatchRatingsTable'

interface Props {
    singleMatch: SingleMatch,
    hideSimulator?: boolean,
    stars?: { home?: number, away?: number },
    context?: {
        date: string,
        season: number,
        round: number,
        series: TeamSortingKey,
        isCup: boolean,
    }
}

const MatchTeamLogo = ({teamId}: {teamId: number}) => {
    const [logoUrl, setLogoUrl] = useState<string>()

    useEffect(() => {
        if (teamId <= 0) return
        let active = true
        getTeamLogo(teamId).then(url => {
            if (active) setLogoUrl(url)
        })
        return () => { active = false }
    }, [teamId])

    return logoUrl && <img className='d-block mx-auto mt-1' src={logoUrl} alt=''
        width={48} height={48} style={{objectFit: 'contain'}} onError={() => setLogoUrl(undefined)}/>
}

const TeamMatchInfo = (props: Props) => {
    const { t, i18n } = useTranslation()
    const { singleMatch, context } = props
    const loadStars = !!singleMatch.matchId && singleMatch.homeTeamId > 0 && singleMatch.awayTeamId > 0
    const fetchedStars = useMatchStars(singleMatch, loadStars && !props.stars)
    const stars = props.stars ?? fetchedStars
    
    return  <div>
        {context && <div className='d-flex flex-wrap justify-content-center gap-2 small text-secondary mb-3'>
            <time dateTime={context.date}>
                {new Intl.DateTimeFormat(i18n.resolvedLanguage, { dateStyle: 'medium', timeZone: 'UTC' })
                    .format(new Date(context.date))}
            </time>
            <span aria-hidden='true'>·</span>
            <span>{t(context.isCup ? 'club_best_matches.cup_round' : 'club_best_matches.league_round', {
                season: context.season, round: context.round,
            })}</span>
            {context.series.leagueUnitId > 0 && context.series.leagueUnitName && <>
                <span aria-hidden='true'>·</span>
                <span>{t('club_best_matches.series')}{' '}
                    <LeagueUnitLink id={context.series.leagueUnitId} text={context.series.leagueUnitName} />
                </span>
            </>}
        </div>}
        <Row className='mb-2'>
            <Col lg={5} className='text-center'>
                <TeamLink id={singleMatch.homeTeamId} text={singleMatch.homeTeamName} forceRefresh={true}/>
                <MatchTeamLogo key={singleMatch.homeTeamId} teamId={singleMatch.homeTeamId}/>
            </Col>
            <Col lg={2} className='text-center'>
                {singleMatch.homeGoals} - {singleMatch.awayGoals} 
                {(singleMatch.matchId !== undefined) ? <ExternalMatchLink id={singleMatch.matchId} /> : <></>}
            </Col>
            <Col lg={5} className='text-center'>
                <TeamLink id={singleMatch.awayTeamId} text={singleMatch.awayTeamName} forceRefresh={true}/>
                <MatchTeamLogo key={singleMatch.awayTeamId} teamId={singleMatch.awayTeamId}/>
            </Col>
        </Row>
        <Container d-flex className='d-flex justify-content-center'>    
            {(props.hideSimulator) ? <></> : <MatchSimulatorInfo singleMatch={singleMatch}/>}
        </Container>
        <Row className='d-flex flex-row justify-content-around align-items-center'>
            <Col lg={3} md={12} className='d-flex justify-content-center'>
                <TeamMatchMetaInfo matchRatings={singleMatch.homeMatchRatings}
                    stars={stars?.home ?? (stars ? null : undefined)} loadingStars={loadStars && !stars} />
            </Col>
            <Col lg={6} md={12} className='d-flex justify-content-center'>
                <TeamMatchRatingsTable homeMatchRatings={singleMatch.homeMatchRatings} awayMatchRatings={singleMatch.awayMatchRatings} />
            </Col>
            <Col lg={3} md={12} className='d-flex justify-content-center'>
                <TeamMatchMetaInfo matchRatings={singleMatch.awayMatchRatings}
                    stars={stars?.away ?? (stars ? null : undefined)} loadingStars={loadStars && !stars} />
            </Col>
        </Row>
    </div>

}

export default TeamMatchInfo
