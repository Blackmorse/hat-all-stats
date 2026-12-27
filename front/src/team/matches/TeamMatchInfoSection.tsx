import React, { type JSX } from 'react'
import TeamMatchInfo from './TeamMatchInfo'
import i18n from '../../i18n'
import { toSingleMatch } from '../../rest/models/match/SingleMatch'
import TeamMatch from '../../rest/models/match/TeamMatch'
import Section, { GSection, SectionState } from '../../common/sections/Section'

interface Props {
    teamMatch: TeamMatch
}

class TeamMatchInfoComponent extends React.Component<Props, SectionState> {

    constructor(props: Props) {
        super(props)
        this.state={collapsed: false}
    }

    render(): JSX.Element {
        return <TeamMatchInfo singleMatch={toSingleMatch(this.props.teamMatch)} />
    }

}

const TeamMatchInfoSection = Section<Props, SectionState, GSection<Props, SectionState>>(TeamMatchInfoComponent, 
    (p) => { return {header: <>{i18n.t('filter.round')} {p.teamMatch.round}</> } })

export default TeamMatchInfoSection
