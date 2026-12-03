package com.dong.remna.core.data.review.di

import com.dong.remna.core.data.review.PlayInAppReview
import com.dong.remna.core.datastore.ReviewPromptDataStore
import com.dong.remna.core.domain.review.InAppReview
import com.dong.remna.core.domain.review.ReviewPromptStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReviewModule {

    @Binds
    @Singleton
    abstract fun bindsInAppReview(impl: PlayInAppReview): InAppReview

    @Binds
    @Singleton
    abstract fun bindsReviewPromptStore(impl: ReviewPromptDataStore): ReviewPromptStore
}
