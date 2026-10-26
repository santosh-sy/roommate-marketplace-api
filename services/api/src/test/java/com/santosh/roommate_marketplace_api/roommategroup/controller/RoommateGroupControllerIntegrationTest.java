package com.santosh.roommate_marketplace_api.roommategroup.controller;

import com.fasterxml.jackson.databind.*;
import com.santosh.roommate_marketplace_api.TestDataCleanup;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @TestDataCleanup
class RoommateGroupControllerIntegrationTest {
 @Autowired MockMvc mvc; @Autowired ObjectMapper mapper;

 @Test void completeInvitationMembershipTransferAndDepartureLifecycle() throws Exception {
  Auth owner=register("group-owner@example.com","Owner"), invitee=register("group-member@example.com","Member"); publish(invitee);
  long groupId=create(owner,"Campus crew");
  mvc.perform(get("/api/roommate-groups/{id}",groupId).with(auth(owner))).andExpect(status().isOk())
    .andExpect(jsonPath("$.ownerId").value(owner.id())).andExpect(jsonPath("$.members[0].email").doesNotExist());
  String created=mvc.perform(post("/api/roommate-groups/{id}/invitations",groupId).with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content("{\"inviteeUserId\":"+invitee.id()+"}"))
    .andExpect(status().isCreated()).andExpect(jsonPath("$.inviteeDisplayName").value("Member User")).andReturn().getResponse().getContentAsString();
  long invitationId=mapper.readTree(created).get("id").asLong();
  mvc.perform(post("/api/roommate-groups/{id}/invitations",groupId).with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content("{\"inviteeUserId\":"+invitee.id()+"}")) .andExpect(status().isConflict());
  mvc.perform(post("/api/roommate-groups/invitations/{id}/accept",invitationId).with(auth(invitee))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
  mvc.perform(post("/api/roommate-groups/invitations/{id}/accept",invitationId).with(auth(invitee))).andExpect(status().isOk());
  mvc.perform(delete("/api/roommate-groups/{id}/members/me",groupId).with(auth(owner))).andExpect(status().isConflict());
  mvc.perform(post("/api/roommate-groups/{id}/transfer-ownership",groupId).with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content("{\"newOwnerUserId\":"+invitee.id()+"}"))
    .andExpect(status().isOk()).andExpect(jsonPath("$.ownerId").value(invitee.id()));
  mvc.perform(delete("/api/roommate-groups/{id}/members/me",groupId).with(auth(owner))).andExpect(status().isNoContent());
 }

 @Test void authorizationValidationAndDeclineAreEnforced() throws Exception {
  Auth owner=register("auth-owner@example.com","Owner"), invitee=register("auth-invitee@example.com","Invitee"), stranger=register("auth-stranger@example.com","Stranger"); publish(invitee);
  mvc.perform(post("/api/roommate-groups").with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content(payload("Bad",1000,500))).andExpect(status().isBadRequest());
  long groupId=create(owner,"Safe group");
  mvc.perform(get("/api/roommate-groups/{id}",groupId).with(auth(stranger))).andExpect(status().isForbidden());
  mvc.perform(put("/api/roommate-groups/{id}",groupId).with(auth(stranger)).contentType(MediaType.APPLICATION_JSON).content(payload("Changed",500,1000))).andExpect(status().isForbidden());
  String body=mvc.perform(post("/api/roommate-groups/{id}/invitations",groupId).with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content("{\"inviteeUserId\":"+invitee.id()+"}")) .andReturn().getResponse().getContentAsString();
  long invitationId=mapper.readTree(body).get("id").asLong();
  mvc.perform(post("/api/roommate-groups/invitations/{id}/accept",invitationId).with(auth(stranger))).andExpect(status().isForbidden());
  mvc.perform(post("/api/roommate-groups/invitations/{id}/decline",invitationId).with(auth(invitee))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DECLINED"));
  mvc.perform(post("/api/roommate-groups/invitations/{id}/decline",invitationId).with(auth(invitee))).andExpect(status().isOk());
  publish(stranger);
  String pending=mvc.perform(post("/api/roommate-groups/{id}/invitations",groupId).with(auth(owner)).contentType(MediaType.APPLICATION_JSON).content("{\"inviteeUserId\":"+stranger.id()+"}")) .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
  long pendingId=mapper.readTree(pending).get("id").asLong();
  mvc.perform(post("/api/roommate-groups/invitations/{id}/cancel",pendingId).with(auth(owner))).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
  mvc.perform(post("/api/roommate-groups/invitations/{id}/cancel",pendingId).with(auth(owner))).andExpect(status().isOk());
 }

 private long create(Auth a,String name)throws Exception {String body=mvc.perform(post("/api/roommate-groups").with(auth(a)).contentType(MediaType.APPLICATION_JSON).content(payload(name,500,1200))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();return mapper.readTree(body).get("id").asLong();}
 private String payload(String name,int min,int max){return "{\"name\":\""+name+"\",\"description\":\"Students looking together\",\"preferredCity\":\"Columbus\",\"preferredUniversity\":\"OSU\",\"budgetMin\":"+min+",\"budgetMax\":"+max+",\"targetMoveInDate\":\"2027-08-01\",\"preferredRoomType\":\"PRIVATE_ROOM\"}";}
 private void publish(Auth a)throws Exception {mvc.perform(put("/api/roommate-profiles/me").with(auth(a)).contentType(MediaType.APPLICATION_JSON).content("{\"displayName\":\"Member User\"}" )).andExpect(status().isOk());mvc.perform(patch("/api/roommate-profiles/me/visibility").with(auth(a)).contentType(MediaType.APPLICATION_JSON).content("{\"visible\":true}" )).andExpect(status().isOk());}
 private Auth register(String email,String first)throws Exception{String b="{\"email\":\""+email+"\",\"password\":\"Password123!\",\"firstName\":\""+first+"\",\"lastName\":\"User\",\"userType\":\"STUDENT\"}";JsonNode n=mapper.readTree(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(b)).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());return new Auth(n.get("accessToken").asText(),n.get("user").get("id").asLong());}
 private org.springframework.test.web.servlet.request.RequestPostProcessor auth(Auth a){return request->{request.addHeader("Authorization","Bearer "+a.token());return request;};}
 record Auth(String token,long id){}
}
