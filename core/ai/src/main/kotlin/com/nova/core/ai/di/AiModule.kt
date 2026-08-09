package com.nova.core.ai.di

import com.nova.core.ai.AiProviderResolver
import com.nova.core.ai.AiProviderResolverImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    abstract fun bindAiProviderResolver(impl: AiProviderResolverImpl): AiProviderResolver
}
