import { Injectable } from '@angular/core';
import { Observable, Subject } from 'rxjs';
import { RedrawService } from '../redraw/redraw.service';

export interface IEvent {
  data: any;
}

@Injectable({
  providedIn: 'root',
})
export class EventService {
  private boardCreateRequestSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardUpdateNameDescriptionSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardSelectedSubject: Subject<IEvent> = new Subject<IEvent>();

  private boardCreatedCompleteRequestSubject: Subject<IEvent> =
    new Subject<IEvent>();
  private boardDeleteRequestSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardDeletedCompleteRequestSubject: Subject<IEvent> =
    new Subject<IEvent>();
  private sideNavClickEvent: Subject<IEvent> = new Subject<IEvent>();
  private sideLayoutSubject: Subject<IEvent> = new Subject<IEvent>();
  private addGadgetSubect: Subject<IEvent> = new Subject<IEvent>();
  private libraryMenuSubject: Subject<IEvent> = new Subject<IEvent>();
  private sideMenuLayoutSelectSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardWidthChangeSubject: Subject<IEvent> = new Subject<IEvent>();
  private rowWidthChangeSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardAddRowSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardRemoveRowSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardMoveRowSubject: Subject<IEvent> = new Subject<IEvent>();
  private boardRowsChangedSubject: Subject<IEvent> = new Subject<IEvent>();
  private gadgetPropertyChangeSubject: Subject<IEvent> = new Subject<IEvent>();
  private gadgetDeleteSubject: Subject<IEvent> = new Subject<IEvent>();
  private gadgetMoveRequestSubject: Subject<IEvent> = new Subject<IEvent>();
  private chartDataChangedSubject: Subject<IEvent> = new Subject<IEvent>();
  private openConfigPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private closeConfigPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private configPanelClosedSubject: Subject<IEvent> = new Subject<IEvent>();
  private closeLibraryPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private openHelpPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private closeHelpPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private openAgentPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private closeAgentPanelSubject: Subject<IEvent> = new Subject<IEvent>();
  private askAssistantSubject: Subject<IEvent> = new Subject<IEvent>();


  private subscribers: Array<Subject<string>> = [];

  // Zoneless Angular only auto-schedules a re-render for a specific set of
  // triggers (template events, signals, async pipe, markForCheck()) — a
  // subscribe() callback reacting to one of these Subjects doesn't
  // qualify. Asking for a redraw after every emit restores the "any event
  // may need a redraw" behavior zone.js used to provide automatically,
  // without requiring every listener across the app to call
  // markForCheck() itself.
  //
  // Emits routinely cascade synchronously (creating a board emits the
  // request, then its completion, and each updates other screens). A redraw
  // is only marked here and drawn later by Angular's scheduler, so the whole
  // cascade settles first and the tree is checked once, when it is stable.
  constructor(private redraw: RedrawService) {}

  emptyEvent: IEvent = {
    data: {},
  };

  private boardsChangedElsewhereSubject = new Subject<IEvent>();

  /** Boards changed somewhere else (another browser, a conflict resolved): redraw from the repository. */
  emitBoardsChangedElsewhereEvent() {
    this.boardsChangedElsewhereSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }
  listenForBoardsChangedElsewhereEvent(): Observable<IEvent> {
    return this.boardsChangedElsewhereSubject.asObservable();
  }

  emitLibraryMenuOpenEvent() {
    this.libraryMenuSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }
  listenForLibraryOpenMenuEvent(): Observable<IEvent> {
    return this.libraryMenuSubject.asObservable();
  }

  emitCloseLibraryPanelEvent() {
    this.closeLibraryPanelSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }
  listenForCloseLibraryPanelEvent(): Observable<IEvent> {
    return this.closeLibraryPanelSubject.asObservable();
  }

  emitBoardMenuSideNavClickEvent() {
    this.sideNavClickEvent.next({ data: {} });
    this.redraw.redraw();
  }
  listenForBoardMenuSideNavClickEvent(): Observable<IEvent> {
    return this.sideNavClickEvent.asObservable();
  }

  emitBoardSelectedEvent(event: IEvent) {
    this.boardSelectedSubject.next(event);
    this.redraw.redraw();
  }
  listenForBoardSelectedEvent(): Observable<IEvent> {
    return this.boardSelectedSubject.asObservable();
  }
  emitBoardCreateRequestEvent(event: IEvent) {
    this.boardCreateRequestSubject.next(event);
    this.redraw.redraw();
  }

  emitBoardCreatedCompleteEvent(event: IEvent) {
    this.boardCreatedCompleteRequestSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardCreateRequestEvent(): Observable<IEvent> {
    return this.boardCreateRequestSubject.asObservable();
  }
  listenForBoardCreatedCompleteEvent(): Observable<IEvent> {
    return this.boardCreatedCompleteRequestSubject.asObservable();
  }

  emitBoardUpdateNameDescription(event: IEvent){
    this.boardUpdateNameDescriptionSubject.next(event);
    this.redraw.redraw();
  }
  listenForBoardUpdateNameDescriptionRequestEvent(): Observable<IEvent> {
    return this.boardUpdateNameDescriptionSubject.asObservable();
  }

  emitBoardDeleteRequestEvent(event: IEvent) {
    this.boardDeleteRequestSubject.next(event);
    this.redraw.redraw();
  }

  emitBoardDeletedCompleteEvent(event: IEvent) {
    this.boardDeletedCompleteRequestSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardDeleteRequestEvent(): Observable<IEvent> {
    return this.boardDeleteRequestSubject.asObservable();
  }
  listenForBoardDeletedCompleteEvent(): Observable<IEvent> {
    return this.boardDeletedCompleteRequestSubject.asObservable();
  }

  emitLibraryAddGadgetEvent(event: IEvent) {
    this.addGadgetSubect.next(event);
    this.redraw.redraw();
  }

  listenForLibraryAddGadgetEvents(): Observable<IEvent> {
    return this.addGadgetSubect.asObservable();
  }

  emitGadgetDeleteEvent(event: IEvent) {
    this.gadgetDeleteSubject.next(event);
    this.redraw.redraw();
  }

  listenForGadgetDeleteEvent(): Observable<IEvent> {
    return this.gadgetDeleteSubject.asObservable();
  }

  emitGadgetMoveRequestEvent(event: IEvent) {
    this.gadgetMoveRequestSubject.next(event);
    this.redraw.redraw();
  }

  listenForGadgetMoveRequestEvent(): Observable<IEvent> {
    return this.gadgetMoveRequestSubject.asObservable();
  }

  emitBoardSideLayoutClickEvent() {
    this.sideLayoutSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForBoardSideLayoutEvent(): Observable<IEvent> {
    return this.sideLayoutSubject.asObservable();
  }

  emitBoardGadgetPropertyChangeEvent(){
    this.gadgetPropertyChangeSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }
  listenForGadgetPropertyChangeEvents(): Observable<IEvent>{
    return this.gadgetPropertyChangeSubject.asObservable();
  }


  addSubscriber(subscriber: any) {
    this.subscribers.push(subscriber);
  }

  unSubscribeAll() {
    this.subscribers.forEach((subscription) => {
      subscription.unsubscribe();
    });
    this.subscribers.length = 0;
  }

  emitLayoutChange(event: IEvent) {
    this.sideMenuLayoutSelectSubject.next(event);
    this.redraw.redraw();
  }

  listenForLayoutChangeEvent(): Observable<IEvent> {
    return this.sideMenuLayoutSelectSubject.asObservable();
  }

  emitBoardWidthChangeEvent(event: IEvent) {
    this.boardWidthChangeSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardWidthChangeEvent(): Observable<IEvent> {
    return this.boardWidthChangeSubject.asObservable();
  }

  /** One row's own width: `{ rowIndex, contentWidth }`, with contentWidth undefined for the board's. */
  emitRowWidthChangeEvent(event: IEvent) {
    this.rowWidthChangeSubject.next(event);
    this.redraw.redraw();
  }
  listenForRowWidthChangeEvent(): Observable<IEvent> {
    return this.rowWidthChangeSubject.asObservable();
  }

  emitBoardAddRowEvent() {
    this.boardAddRowSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForBoardAddRowEvent(): Observable<IEvent> {
    return this.boardAddRowSubject.asObservable();
  }

  emitBoardRemoveRowEvent(event: IEvent) {
    this.boardRemoveRowSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardRemoveRowEvent(): Observable<IEvent> {
    return this.boardRemoveRowSubject.asObservable();
  }

  emitBoardMoveRowEvent(event: IEvent) {
    this.boardMoveRowSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardMoveRowEvent(): Observable<IEvent> {
    return this.boardMoveRowSubject.asObservable();
  }

  // Emitted by the board once a row add/remove/layout change has been applied
  // and saved. The layout panel owns no board state of its own, so it uses
  // this to re-read the board and refresh its row list.
  emitBoardRowsChangedEvent(event: IEvent) {
    this.boardRowsChangedSubject.next(event);
    this.redraw.redraw();
  }

  listenForBoardRowsChangedEvent(): Observable<IEvent> {
    return this.boardRowsChangedSubject.asObservable();
  }



  emitChartDataChanged(event: IEvent) {
    console.log('EventService: Emitting chart data change:', event);
    this.chartDataChangedSubject.next(event);
    this.redraw.redraw();
  }

  listenForChartDataChangedEvent(): Observable<IEvent> {
    return this.chartDataChangedSubject.asObservable();
  }

  emitOpenConfigPanelEvent(event: IEvent) {
    this.openConfigPanelSubject.next(event);
    this.redraw.redraw();
  }

  listenForOpenConfigPanelEvent(): Observable<IEvent> {
    return this.openConfigPanelSubject.asObservable();
  }

  emitCloseConfigPanelEvent() {
    this.closeConfigPanelSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForCloseConfigPanelEvent(): Observable<IEvent> {
    return this.closeConfigPanelSubject.asObservable();
  }

  // Fired once the config panel drawer has actually finished closing,
  // regardless of why (close button, backdrop click, escape key, or being
  // closed programmatically e.g. by opening another side panel) — the
  // single reliable signal for "this gadget instance is no longer being
  // configured", unlike emitCloseConfigPanelEvent which is only a request.
  emitConfigPanelClosedEvent(event: IEvent) {
    this.configPanelClosedSubject.next(event);
    this.redraw.redraw();
  }

  listenForConfigPanelClosedEvent(): Observable<IEvent> {
    return this.configPanelClosedSubject.asObservable();
  }

  emitOpenHelpPanelEvent(event: IEvent) {
    this.openHelpPanelSubject.next(event);
    this.redraw.redraw();
  }

  listenForOpenHelpPanelEvent(): Observable<IEvent> {
    return this.openHelpPanelSubject.asObservable();
  }

  emitCloseHelpPanelEvent() {
    this.closeHelpPanelSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForCloseHelpPanelEvent(): Observable<IEvent> {
    return this.closeHelpPanelSubject.asObservable();
  }

  emitOpenAgentPanelEvent() {
    this.openAgentPanelSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForOpenAgentPanelEvent(): Observable<IEvent> {
    return this.openAgentPanelSubject.asObservable();
  }

  emitCloseAgentPanelEvent() {
    this.closeAgentPanelSubject.next(this.emptyEvent);
    this.redraw.redraw();
  }

  listenForCloseAgentPanelEvent(): Observable<IEvent> {
    return this.closeAgentPanelSubject.asObservable();
  }

  /** Opens the assistant panel and sends it a message, such as *Ask the assistant* on a problem (INC-03e). */
  emitAskAssistantEvent(text: string) {
    this.openAgentPanelSubject.next(this.emptyEvent);
    this.askAssistantSubject.next({ data: text });
    this.redraw.redraw();
  }

  listenForAskAssistantEvent(): Observable<IEvent> {
    return this.askAssistantSubject.asObservable();
  }
}
//emitScheduledEventDataChanged