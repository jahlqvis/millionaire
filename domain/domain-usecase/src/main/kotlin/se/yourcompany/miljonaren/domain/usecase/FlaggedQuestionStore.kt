package se.yourcompany.miljonaren.domain.usecase

import se.yourcompany.miljonaren.domain.model.FlaggedQuestion

interface FlaggedQuestionStore {
    var flaggedQuestions: List<FlaggedQuestion>
}
