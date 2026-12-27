import React from 'react'
import {MatchRatings} from '../../rest/models/match/TeamMatch'
import { Translation } from 'react-i18next'
import StarIcon from '@mui/icons-material/Star'
import '../../i18n'
import Mappings from '../../common/enums/Mappings'

interface Props {
    matchRatings: MatchRatings,
    stars?: number | null,
    loadingStars?: boolean
}

class TeamMatchMetaInfo extends React.Component<Props> {
    render() {
        const { matchRatings, stars, loadingStars } = this.props

        return <Translation>{
            (t, { i18n }) => <table
            className='small-font border border-1 bg-light shadow-sm border-secondary overflow-visible mt-2 table'
            >
            <tbody>
                <tr>
                    <td className='text-center align-middle'>{t('table.hatstats')}</td>
                    <td className='text-end ' >{matchRatings.ratingMidfield * 3 + matchRatings.ratingLeftAtt + matchRatings.ratingMidAtt + matchRatings.ratingRightAtt + matchRatings.ratingLeftDef + matchRatings.ratingMidDef + matchRatings.ratingRightDef}</td>
                </tr>
                {(stars !== undefined || loadingStars) && <tr>
                    <td className='text-center align-middle'>{t('club_best_matches.stars')}</td>
                    <td className='text-end text-nowrap'>
                        {loadingStars ? '…' : stars == null ? '—' : <>
                            {new Intl.NumberFormat(i18n.resolvedLanguage).format(stars)}
                            <StarIcon className='text-warning ms-1' fontSize='small' aria-hidden='true' />
                        </>}
                    </td>
                </tr>}
                <tr>
                    <td className='text-center align-middle'>{t('matches.formation')}</td>
                    <td className='text-end' >{matchRatings.formation}</td>
                </tr>
                <tr>
                    <td className='text-center align-middle'>{t('match.tactic')}</td>
                    <td className='text-end' >{t(Mappings.tacticType.get(matchRatings.tacticType) || '')}</td>
                </tr>
                <tr>
                    <td className='text-center align-middle'>{t('match.tactic_skill')}</td>
                    <td className='text-end' >{matchRatings.tacticSkill}</td>
                </tr>
            </tbody>
        </table>
    }
    </Translation>
    }
}

export default TeamMatchMetaInfo
