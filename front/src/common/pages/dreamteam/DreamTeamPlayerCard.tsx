import React from 'react'
import { ratingFormatter } from '../../Formatters'
import TeamLink from '../../links/TeamLink';
import LeagueUnitLink from '../../links/LeagueUnitLink';
import type { DreamTeamCardPlayer } from '../../../rest/models/player/DreamTeamPlayer';
import { Card } from 'react-bootstrap';
import PlayerLink from '../../links/PlayerLink';
import PlayerAvatar from '../../elements/PlayerAvatar';

interface Props {
    dreamTeamPlayerPosition?: { player?: DreamTeamCardPlayer, position: string },
    showTeamCountryFlag?: boolean,
    hideClubInfo?: boolean,
    stat?: React.ReactNode
}

class DreamTeamPlayerCard extends React.Component<Props> {
    render() {

        if(this.props.dreamTeamPlayerPosition === undefined) {
            return <></>
        }
        let content = <></>
        
        if (this.props.dreamTeamPlayerPosition.player !== undefined) {
            const { playerSortingKey } = this.props.dreamTeamPlayerPosition.player;
            content = <>
                <div className="d-flex justify-content-center mb-2">
                    <PlayerAvatar parts={this.props.dreamTeamPlayerPosition.player.avatar ?? []} scale={0.5} />
                </div>
                <span className='text-center'>
                    <PlayerLink 
                        id={this.props.dreamTeamPlayerPosition.player!.playerSortingKey.playerId} 
                        text={this.props.dreamTeamPlayerPosition.player?.playerSortingKey.firstName + ' ' + this.props.dreamTeamPlayerPosition.player.playerSortingKey.lastName} 
                        externalLink
                        nationality={this.props.dreamTeamPlayerPosition.player.playerSortingKey.nationality}
                    />
                </span>
                {!this.props.hideClubInfo && 'teamId' in playerSortingKey && <>
                    <span className='text-center'>
                        <TeamLink id={playerSortingKey.teamId}
                            text={playerSortingKey.teamName}
                            flagCountryNumber={this.props.showTeamCountryFlag ? playerSortingKey.leagueId : undefined}/>
                    </span>
                    <span className='text-center'>
                        <LeagueUnitLink text={playerSortingKey.leagueUnitName}
                            id={playerSortingKey.leagueUnitId} />
                    </span>
                </>}
                <span className='text-center'>{ratingFormatter(this.props.dreamTeamPlayerPosition.player.rating)}</span>
                {this.props.stat && <span className="text-center">{this.props.stat}</span>}
            </>
        }
        
        return <Card className='h-100 small-font shadow-sm mx-1'>
            <Card.Header className='text-center'>{this.props.dreamTeamPlayerPosition.position}</Card.Header>
            <Card.Body className='d-flex flex-column justify-content-center'>{content}</Card.Body>
        </Card>
    }
}

export default DreamTeamPlayerCard
