import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { ActivatedRouteSnapshot, provideRouter, Route, withViewTransitions } from '@angular/router';
import { authInterceptor } from './core/http/auth.interceptor';
import { routes } from './app.routes';

function pageOf(snapshot: ActivatedRouteSnapshot): Route | null {
  return snapshot.firstChild ? pageOf(snapshot.firstChild) : snapshot.routeConfig;
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideHttpClient(withInterceptors([authInterceptor])),
    // Route changes animate with the View Transitions API (docs/DESIGN.md → Motion)
    provideRouter(
      routes,
      withViewTransitions({
        // Same page, other query parameters (search filters, page number): no page animation
        onViewTransitionCreated: ({ transition, from, to }) => {
          if (pageOf(from) === pageOf(to)) {
            transition.skipTransition();
          }
        },
      }),
    ),
  ],
};
