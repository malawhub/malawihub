import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2";
const cors={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, x-client-info, apikey, content-type"};
const json=(body:unknown,status=200)=>new Response(JSON.stringify(body),{status,headers:{...cors,"Content-Type":"application/json"}});
async function sendWelcomeEmail(url:string,service:string,userId:string,username:string,password:string){const r=await fetch(`${url}/functions/v1/send-student-welcome-email`,{method:"POST",headers:{"Authorization":`Bearer ${service}`,"Content-Type":"application/json"},body:JSON.stringify({user_id:userId,username,password})});const data=await r.json().catch(()=>({error:"Invalid email service response"}));if(!r.ok)throw new Error(data?.error||`Email service failed (${r.status})`);return data;}
function cleanUsername(v:string){return v.trim().toLowerCase().replace(/[^a-z0-9._-]/g,"").slice(0,30)}
Deno.serve(async(req)=>{if(req.method==="OPTIONS")return new Response("ok",{headers:cors});try{const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");if(!url||!key)return json({error:"Server configuration is missing"},500);const admin=createClient(url,key);const token=(req.headers.get("Authorization")||"").replace(/^Bearer\s+/i,"").trim();if(!token)return json({error:"Unauthorized"},401);const {data:{user},error:ue}=await admin.auth.getUser(token);if(ue||!user)return json({error:"Invalid session"},401);const {data:profile,error:pe}=await admin.from("profiles").select("role,can_register_students").eq("id",user.id).maybeSingle();if(pe)throw pe;
const {data:teacherArea,error:teacherAreaError}=await admin.from("user_area_roles").select("area").eq("user_id",user.id).eq("area","teacher").maybeSingle();if(teacherAreaError)throw teacherAreaError;
const body=await req.json().catch(()=>({}));const action=body.action||"list";const isAdmin=profile?.role==="admin",isTeacher=teacherArea?.area==="teacher"||profile?.role==="teacher",isStudent=profile?.role==="student";if(!isAdmin&&!isTeacher&&!isStudent)return json({error:"Teacher, student or administrator access required"},403);
if(action==="list_classes"){if(!isAdmin)return json({error:"Administrator access required"},403);const {data,error}=await admin.from("online_classes").select("id,join_code,title,subject,teacher_id,duration_minutes,starts_at,status,created_at").order("created_at",{ascending:false});if(error)throw error;return json({classes:data||[]});}
if(action==="create_class"){
  if(!isTeacher&&!isAdmin)return json({error:"Teacher access required"},403);
  const title=String(body.title||"").trim();
  const subject=String(body.subject||"").trim();
  const joinCode=String(body.join_code||"").trim().toUpperCase().replace(/[^A-Z0-9_-]/g,"").slice(0,32);
  const duration=Math.min(240,Math.max(5,Number(body.duration_minutes)||60));
  if(title.length<2||title.length>120)return json({error:"Class title must contain 2 to 120 characters."},400);
  if(subject.length>100)return json({error:"Subject must be 100 characters or fewer."},400);
  if(joinCode.length<4)return json({error:"Generate a valid class code before creating the class."},400);
  const {data:duplicate,error:duplicateError}=await admin.from("online_classes").select("id").eq("join_code",joinCode).maybeSingle();
  if(duplicateError)throw duplicateError;
  if(duplicate)return json({error:"That class code is already in use. Generate another code and try again."},409);
  const startsAt=new Date().toISOString();
  const {data:created,error:createError}=await admin.from("online_classes").insert({
    title,subject,join_code:joinCode,teacher_id:user.id,duration_minutes:duration,
    starts_at:startsAt,status:"live"
  }).select("id,join_code,title,subject,teacher_id,duration_minutes,starts_at,status,created_at").single();
  if(createError){
    if(createError.code==="23505")return json({error:"That class code is already in use. Generate another code and try again."},409);
    throw createError;
  }
  return json({ok:true,class:created});
}
if(action==="start_class"){if(!isAdmin&&!isTeacher)return json({error:"Teacher or administrator access required"},403);const classId=String(body.class_id||"");const duration=Math.min(240,Math.max(5,Number(body.duration_minutes)||60));if(!classId)return json({error:"Class ID is required."},400);const startsAt=new Date().toISOString();let updateQuery=admin.from("online_classes").update({duration_minutes:duration,status:"live",starts_at:startsAt}).eq("id",classId);if(!isAdmin)updateQuery=updateQuery.eq("teacher_id",user.id);const {data,error}=await updateQuery.select("id,join_code,title,subject,teacher_id,duration_minutes,starts_at,status").maybeSingle();if(error)throw error;if(!data)return json({error:"Class not found or you do not own this class."},404);return json({ok:true,class:data});}
if(action==="end_class"){if(!isAdmin&&!isTeacher)return json({error:"Teacher or administrator access required"},403);const classId=String(body.class_id||"");if(!classId)return json({error:"Class ID is required."},400);let updateQuery=admin.from("online_classes").update({status:"ended"}).eq("id",classId);if(!isAdmin)updateQuery=updateQuery.eq("teacher_id",user.id);const {data,error}=await updateQuery.select("id,join_code,title,subject,teacher_id,duration_minutes,starts_at,status").maybeSingle();if(error)throw error;if(!data)return json({error:"Class not found or you do not own this class."},404);return json({ok:true,class:data});}
if(action==="list"){if(!isAdmin)return json({error:"Administrator access required"},403);const {data,error}=await admin.from("profiles").select("id,email,username,role,full_name,can_register_students,created_at").eq("role","teacher").order("created_at",{ascending:false});if(error)throw error;return json({teachers:data||[]});}
if(action==="unregister_self"){
   if(!isTeacher&&!isStudent&&!isAdmin)return json({error:"Only teacher or student accounts can unregister here."},403);
   if(isAdmin)return json({error:"Administrator accounts cannot be unregistered from this portal."},403);
   const targetId=user.id;
   if(isTeacher){const {error:classError}=await admin.from("online_classes").update({teacher_id:null}).eq("teacher_id",targetId);if(classError)throw classError;}
   const {error:authDeleteError}=await admin.auth.admin.deleteUser(targetId);
   if(authDeleteError)throw new Error("Could not delete authentication account: "+authDeleteError.message);
   const {error:areaDeleteError}=await admin.from("user_area_roles").delete().eq("user_id",targetId);
   if(areaDeleteError)throw new Error("Account deleted but area-role cleanup failed: "+areaDeleteError.message);
   const {error:profileDeleteError}=await admin.from("profiles").delete().eq("id",targetId);
   if(profileDeleteError)throw new Error("Account deleted but profile cleanup failed: "+profileDeleteError.message);
   return json({ok:true,deleted:true});
 }
 if(action==="list_class_students"){
  const classId=String(body.class_id||"");
  if(!classId)return json({error:"Class ID is required."},400);
  if(!isAdmin){
    if(!isTeacher)return json({error:"Teacher access required"},403);
    const {data:ownedClass,error:ownedClassError}=await admin.from("online_classes").select("id").eq("id",classId).eq("teacher_id",user.id).maybeSingle();
    if(ownedClassError)throw ownedClassError;
    if(!ownedClass)return json({error:"You can only view students enrolled in your own class."},403);
  }
  const {data:enrollments,error:ee}=await admin.from("online_class_enrollments").select("student_id,joined_at").eq("class_id",classId).order("joined_at",{ascending:true});
  if(ee)throw ee;
  const ids=(enrollments||[]).map((x:any)=>x.student_id).filter(Boolean);
  if(!ids.length)return json({students:[]});
  const {data:profiles,error:pe2}=await admin.from("profiles").select("id,email,username,full_name,role").in("id",ids).eq("role","student");
  if(pe2)throw pe2;
  const byId=new Map((profiles||[]).map((p:any)=>[p.id,p]));
  const students=(enrollments||[]).map((e:any)=>{const p=byId.get(e.student_id);return {id:e.student_id,name:p?.full_name||p?.username||p?.email||"Student",email:p?.email||"",username:p?.username||"",joined_at:e.joined_at};}).filter((x:any)=>x.id);
  return json({students});
}
if(action==="list_students"){
  if(!isAdmin)return json({error:"Administrator access required"},403);
  const {data,error}=await admin.from("profiles").select("id,email,username,role,full_name,created_at").eq("role","student").order("created_at",{ascending:false});
  if(error)throw error;
  return json({students:data||[]});
}
if(action==="unregister_user"){
   if(!isAdmin)return json({error:"Administrator access required"},403);
   const targetId=String(body.user_id||"");
   const targetRole=String(body.role||"");
   if(!targetId||!["student","teacher"].includes(targetRole))return json({error:"Student or teacher account is required."},400);
   const {data:target,error:targetError}=await admin.from("profiles").select("id,role").eq("id",targetId).maybeSingle();
   if(targetError)throw targetError;
   if(!target||target.role!==targetRole)return json({error:"Account not found or role has changed."},404);
   if(targetRole==="teacher"){const {error:classError}=await admin.from("online_classes").update({teacher_id:null}).eq("teacher_id",targetId);if(classError)throw new Error("Could not detach teacher from classes: "+classError.message);}
   const {error:authDeleteError}=await admin.auth.admin.deleteUser(targetId);
   if(authDeleteError)throw new Error("Supabase could not delete the authentication account: "+authDeleteError.message);
   const {error:areaDeleteError}=await admin.from("user_area_roles").delete().eq("user_id",targetId);
   if(areaDeleteError)throw new Error("Authentication account deleted, but area-role cleanup failed: "+areaDeleteError.message);
   const {error:profileDeleteError}=await admin.from("profiles").delete().eq("id",targetId).eq("role",targetRole);
   if(profileDeleteError)throw new Error("Authentication account deleted, but profile cleanup failed: "+profileDeleteError.message);
   return json({ok:true,deleted:true});
 }
 if(action==="register_teacher"){if(!isAdmin)return json({error:"Administrator access required"},403);const email=String(body.email||"").trim().toLowerCase(),password=String(body.password||""),name=String(body.name||"").trim();if(!email.includes("@"))return json({error:"Enter a valid teacher email."},400);if(password.length<8)return json({error:"Teacher password must be at least 8 characters."},400);const {data,error}=await admin.auth.admin.listUsers({page:1,perPage:1000});if(error)throw error;const found=(data.users||[]).find(u=>(u.email||"").toLowerCase()===email);if(found){const {data:existingProfile,error:ep}=await admin.from("profiles").select("role,full_name").eq("id",found.id).maybeSingle();if(ep)throw ep;const demoteAdminToTeacher=existingProfile?.role==="admin"&&email==="rasheedfoster05@gmail.com";if(existingProfile?.role==="admin"&&!demoteAdminToTeacher)return json({error:"Administrator accounts cannot be registered as teachers unless the administrator has specifically approved this account conversion."},409);const {error:e}=await admin.auth.admin.updateUserById(found.id,{password,user_metadata:{...(found.user_metadata||{}),full_name:name||existingProfile?.full_name||email,role:"teacher"}});if(e)throw e;if(demoteAdminToTeacher){const {error:roleError}=await admin.from("profiles").update({role:"teacher",full_name:name||existingProfile?.full_name||email,email}).eq("id",found.id);if(roleError)throw roleError;const {error:adminAreaError}=await admin.from("user_area_roles").delete().eq("user_id",found.id).eq("area","admin");if(adminAreaError)throw adminAreaError;}const {error:areaError}=await admin.from("user_area_roles").upsert({user_id:found.id,area:"teacher",display_name:name||existingProfile?.full_name||email},{onConflict:"user_id,area"});if(areaError)throw areaError;if(!existingProfile&&!demoteAdminToTeacher){const {error:profileCreateError}=await admin.from("profiles").upsert({id:found.id,email,role:"teacher",full_name:name||email},{onConflict:"id"});if(profileCreateError)throw profileCreateError;}else if(existingProfile?.role==="teacher"){const {error:profileUpdateError}=await admin.from("profiles").update({email,full_name:name||existingProfile.full_name||email}).eq("id",found.id);if(profileUpdateError)throw profileUpdateError;}return json({ok:true,teacher:{id:found.id,email,role:"teacher",name:name||existingProfile?.full_name||email},existing:true,multi_area:!demoteAdminToTeacher&&existingProfile?.role!=="teacher",converted_from_admin:demoteAdminToTeacher});}const {data:created,error:ce}=await admin.auth.admin.createUser({email,password,email_confirm:true,user_metadata:{full_name:name||email}});if(ce||!created.user)throw ce||new Error("Could not create teacher account");const {error:pe3}=await admin.from("profiles").upsert({id:created.user.id,email,role:"teacher",full_name:name||email},{onConflict:"id"});if(pe3)throw pe3;return json({ok:true,teacher:{id:created.user.id,email,role:"teacher",name:name||email},existing:false});}
if(action==="set_student_registration"){if(!isAdmin)return json({error:"Administrator access required"},403);const teacherId=String(body.teacher_id||"");if(!teacherId)return json({error:"Teacher ID is required."},400);const {error}=await admin.from("profiles").update({can_register_students:Boolean(body.allowed)}).eq("id",teacherId).eq("role","teacher");if(error)throw error;return json({ok:true});}
if(action==="remove"){if(!isAdmin)return json({error:"Administrator access required"},403);const teacherId=String(body.teacher_id||"");if(!teacherId)return json({error:"Teacher ID is required."},400);await admin.from("online_classes").update({teacher_id:null}).eq("teacher_id",teacherId);const {error:profileDeleteError}=await admin.from("profiles").delete().eq("id",teacherId).eq("role","teacher");if(profileDeleteError)throw profileDeleteError;const {error:deleteError}=await admin.auth.admin.deleteUser(teacherId);if(deleteError)throw deleteError;return json({ok:true});}
if(action==="register_student"){
if(!isAdmin&&!isTeacher)return json({error:"Administrator or authorised teacher access required."},403);
if(!isAdmin&&!profile?.can_register_students)return json({error:"Student registration permission has not been granted to this teacher."},403);
const email=String(body.email||"").trim().toLowerCase(),password=String(body.password||""),name=String(body.name||"").trim(),username=cleanUsername(String(body.username||""));if(!email.includes("@"))return json({error:"Enter a valid student email."},400);if(password.length<8)return json({error:"Student password must be at least 8 characters."},400);if(!name)return json({error:"Enter the student's full name."},400);if(username.length<3)return json({error:"Enter a username of at least 3 letters or numbers."},400);const {data:usernameOwner,error:usernameError}=await admin.from("profiles").select("id").ilike("username",username).maybeSingle();if(usernameError)throw usernameError;if(usernameOwner&&usernameOwner.id!==user.id)return json({error:"That username is already in use. Choose another username."},409);
const {data,error}=await admin.auth.admin.listUsers({page:1,perPage:1000});if(error)throw error;const found=(data.users||[]).find(u=>(u.email||"").toLowerCase()===email);
if(found){const {data:existingProfile,error:ep}=await admin.from("profiles").select("role,full_name").eq("id",found.id).maybeSingle();if(ep)throw ep;if(existingProfile?.role==="admin")return json({error:"Administrator accounts cannot be registered as students."},409);const {error:e}=await admin.auth.admin.updateUserById(found.id,{password,user_metadata:{...(found.user_metadata||{}),full_name:name}});if(e)throw e;const {error:areaError}=await admin.from("user_area_roles").upsert({user_id:found.id,area:"student",display_name:name},{onConflict:"user_id,area"});if(areaError)throw areaError;if(!existingProfile){const {error:profileCreateError}=await admin.from("profiles").upsert({id:found.id,email,username,role:"student",full_name:name},{onConflict:"id"});if(profileCreateError)throw profileCreateError;}else if(existingProfile.role==="student"){const {error:profileUpdateError}=await admin.from("profiles").update({email,username,full_name:name}).eq("id",found.id);if(profileUpdateError)throw profileUpdateError;}let emailSent=true,emailError="";try{await sendWelcomeEmail(url,key,found.id,username,password);}catch(e){emailSent=false;emailError=e instanceof Error?e.message:"Email failed";}return json({ok:true,student:{id:found.id,email,name,username},existing:true,multi_area:existingProfile?.role!=="student",email_sent:emailSent,email_error:emailError||undefined});}
const {data:created,error:ce}=await admin.auth.admin.createUser({email,email_confirm:true,password,user_metadata:{full_name:name}});if(ce||!created.user)throw ce||new Error("Could not create student account");const {error:pe3}=await admin.from("profiles").upsert({id:created.user.id,email,username,role:"student",full_name:name},{onConflict:"id"});if(pe3)throw pe3;let emailSent=true,emailError="";try{await sendWelcomeEmail(url,key,created.user.id,username,password);}catch(e){emailSent=false;emailError=e instanceof Error?e.message:"Email failed";}return json({ok:true,student:{id:created.user.id,email,name,username},existing:false,email_sent:emailSent,email_error:emailError||undefined});}
return json({error:"Unknown action"},400);}catch(e){console.error("online-class-teacher-admin",e);return json({error:e instanceof Error?e.message:"Server error"},500)}});